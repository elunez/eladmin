/*
 *  Copyright 2019-2025 Zheng Jie
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package me.zhengjie.modules.maint.util;

import com.alibaba.druid.pool.DruidDataSource;
import com.alibaba.druid.util.StringUtils;
import lombok.extern.slf4j.Slf4j;
import me.zhengjie.exception.BadRequestException;
import me.zhengjie.modules.maint.domain.enums.DataTypeEnum;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * @author /
 */
@Slf4j
public class SqlUtils {

	/**
	 * 获取数据源
	 *
	 * @param jdbcUrl /
	 * @param userName /
	 * @param password /
	 * @return DataSource
	 */
	private static DruidDataSource getDataSource(String jdbcUrl, String userName, String password) throws SQLException {
		jdbcUrl = jdbcUrl.trim();
		boolean mysql = MySqlJdbcUrlPolicy.validateIfMySql(jdbcUrl);
		String className = DriverManager.getDriver(jdbcUrl).getClass().getName();
		DruidDataSource druidDataSource = new DruidDataSource();
		if (StringUtils.isEmpty(className)) {
			DataTypeEnum dataTypeEnum = DataTypeEnum.urlOf(jdbcUrl);
			if (null == dataTypeEnum) {
				throw new BadRequestException("不支持该数据库类型");
			}
			druidDataSource.setDriverClassName(dataTypeEnum.getDriver());
		} else {
			druidDataSource.setDriverClassName(className);
		}

		if (mysql) {
			druidDataSource.addConnectionProperty("allowLoadLocalInfile", "false");
			druidDataSource.addConnectionProperty("allowUrlInLocalInfile", "false");
		} else {
			jdbcUrl = sanitizeJdbcUrl(jdbcUrl);
		}

		druidDataSource.setUrl(jdbcUrl);
		druidDataSource.setUsername(userName);
		druidDataSource.setPassword(password);
		// 配置获取连接等待超时的时间
		druidDataSource.setMaxWait(3000);
		// 配置初始化大小、最小、最大
		druidDataSource.setInitialSize(1);
		druidDataSource.setMinIdle(1);
		druidDataSource.setMaxActive(1);

		// 如果链接出现异常则直接判定为失败而不是一直重试
		druidDataSource.setBreakAfterAcquireFailure(true);
		return druidDataSource;
	}

	public static boolean testConnection(String jdbcUrl, String userName, String password) {
		try (DruidDataSource dataSource = getDataSource(jdbcUrl, userName, password);
			 Connection connection = dataSource.getConnection()) {
			return connection != null && connection.isValid(5);
		} catch (SQLException | RuntimeException e) {
			log.warn("测试数据库连接失败，异常类型 {}", e.getClass().getSimpleName());
			return false;
		}
	}

	public static void executeFile(String jdbcUrl, String userName, String password, InputStream sqlFile) {
		List<String> statements;
		try {
			statements = readSqlList(sqlFile);
		} catch (IOException e) {
			throw new BadRequestException("无法读取上传的 SQL 脚本");
		}
		if (statements.isEmpty()) {
			throw new BadRequestException("SQL 脚本没有可执行的语句");
		}

		try (DruidDataSource dataSource = getDataSource(jdbcUrl, userName, password);
			 Connection connection = dataSource.getConnection()) {
			if (connection == null) {
				throw new BadRequestException("无法连接目标数据库");
			}
			try {
				batchExecute(connection, statements);
			} catch (SQLException e) {
				String details = sqlErrorDetails(e);
				log.warn("SQL 脚本执行失败，{}", details);
				throw new BadRequestException("SQL 脚本执行失败（" + details + "），部分语句可能已执行");
			}
		} catch (SQLException e) {
			String details = sqlErrorDetails(e);
			log.warn("数据库连接或释放失败，{}", details);
			throw new BadRequestException("数据库连接或释放失败（" + details + "），请核对执行结果");
		}
	}

	private static void batchExecute(Connection connection, List<String> statements) throws SQLException {
		try (Statement statement = connection.createStatement()) {
			for (String sql : statements) {
				statement.addBatch(sql);
			}
			int[] results = statement.executeBatch();
			if (results.length != statements.size() || Arrays.stream(results).anyMatch(result -> result == Statement.EXECUTE_FAILED)) {
				throw new SQLException("SQL 批处理未完成");
			}
		}
	}

	private static String sqlErrorDetails(SQLException e) {
		String state = e.getSQLState();
		if (state == null || !state.matches("[A-Z0-9]{5}")) {
			state = "未知";
		}
		return "SQLState " + state + "，错误代码 " + e.getErrorCode();
	}

	private static List<String> readSqlList(InputStream sqlFile) throws IOException {
		List<String> statements = new ArrayList<>();
		StringBuilder statement = new StringBuilder();
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(sqlFile, StandardCharsets.UTF_8))) {
			String line;
			while ((line = reader.readLine()) != null) {
				statement.append(line).append('\n');
				if (line.trim().endsWith(";")) {
					addStatement(statements, statement);
					statement.setLength(0);
				}
			}
		}
		addStatement(statements, statement);
		return statements;
	}

	private static void addStatement(List<String> statements, StringBuilder statement) {
		String sql = statement.toString().trim();
		if (sql.endsWith(";")) {
			sql = sql.substring(0, sql.length() - 1).trim();
		}
		if (!sql.isEmpty()) {
			statements.add(sql);
		}
	}

	/**
	 * 去除不安全的参数
	 * @param jdbcUrl /
	 * @return /
	 */
	private static String sanitizeJdbcUrl(String jdbcUrl) {
		// 定义不安全参数和其安全替代值
		String[][] unsafeParams = {
				// allowLoadLocalInfile：允许使用 LOAD DATA LOCAL INFILE，可能导致文件泄露
				{"allowLoadLocalInfile", "false"},
				// allowUrlInLocalInfile：允许在 LOAD DATA LOCAL INFILE 中使用 URL，可能导致未经授权的文件访问
				{"allowUrlInLocalInfile", "false"},
				// autoDeserialize：允许自动反序列化对象，可能导致反序列化漏洞
				{"autoDeserialize", "false"},
				// allowNanAndInf：允许使用 NaN 和 Infinity 作为数字值，可能导致不一致的数据处理
				{"allowNanAndInf", "false"},
				// allowMultiQueries：允许在一个语句中执行多个查询，可能导致 SQL 注入攻击
				{"allowMultiQueries", "false"},
				// allowPublicKeyRetrieval：允许从服务器检索公钥，可能导致中间人攻击
				{"allowPublicKeyRetrieval", "false"}
		};

		// 替换不安全的参数
		for (String[] param : unsafeParams) {
			jdbcUrl = jdbcUrl.replaceAll("(?i)" + param[0] + "=true", param[0] + "=" + param[1]);
		}
		return jdbcUrl;
	}
}
