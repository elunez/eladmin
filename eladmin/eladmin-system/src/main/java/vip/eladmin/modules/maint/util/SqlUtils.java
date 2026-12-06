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
package vip.eladmin.modules.maint.util;

import com.alibaba.druid.pool.DruidDataSource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vip.eladmin.exception.BadRequestException;
import org.springframework.stereotype.Component;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * @author /
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SqlUtils {

	private final JdbcTargetPolicy targetPolicy;

	public void validateJdbcUrl(String jdbcUrl) {
		if (jdbcUrl == null || jdbcUrl.trim().isEmpty()) {
			throw new BadRequestException("请填写 JDBC 连接地址");
		}
		targetPolicy.validate(MySqlJdbcUrlPolicy.parse(jdbcUrl.trim()));
	}

	public String visibleJdbcUrl(String jdbcUrl) {
		return MySqlJdbcUrlPolicy.visibleJdbcUrl(jdbcUrl);
	}

	/**
	 * 获取数据源
	 *
	 * @param jdbcUrl /
	 * @param userName /
	 * @param password /
	 * @return DataSource
	 */
	private DruidDataSource getDataSource(String jdbcUrl, String userName, String password) {
		validateJdbcUrl(jdbcUrl);
		jdbcUrl = jdbcUrl.trim();
		DruidDataSource druidDataSource = new DruidDataSource();
		druidDataSource.setDriverClassName(jdbcUrl.startsWith("jdbc:p6spy:")
				? "com.p6spy.engine.spy.P6SpyDriver" : "com.mysql.cj.jdbc.Driver");
		druidDataSource.addConnectionProperty("socketFactory", MaintenanceJdbcSocketFactory.class.getName());
		druidDataSource.addConnectionProperty("allowLoadLocalInfile", "false");
		druidDataSource.addConnectionProperty("allowUrlInLocalInfile", "false");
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

	public boolean testConnection(String jdbcUrl, String userName, String password) {
		try (DruidDataSource dataSource = getDataSource(jdbcUrl, userName, password);
			 Connection connection = dataSource.getConnection()) {
			return connection != null && connection.isValid(5);
		} catch (BadRequestException e) {
			throw e;
		} catch (SQLException | RuntimeException e) {
			checkTargetDenied(e);
			log.warn("测试数据库连接失败，异常类型 {}", e.getClass().getSimpleName());
			return false;
		}
	}

	public void executeFile(String jdbcUrl, String userName, String password, InputStream sqlFile) {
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
			checkTargetDenied(e);
			String details = sqlErrorDetails(e);
			log.warn("数据库连接或释放失败，{}", details);
			throw new BadRequestException("数据库连接或释放失败（" + details + "），请核对执行结果");
		}
	}

	private static void checkTargetDenied(Throwable error) {
		for (Throwable cause = error; cause != null && cause != cause.getCause(); cause = cause.getCause()) {
			if (cause instanceof MaintenanceJdbcSocketFactory.TargetDeniedException) {
				throw new BadRequestException(JdbcTargetPolicy.DENIED);
			}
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

}
