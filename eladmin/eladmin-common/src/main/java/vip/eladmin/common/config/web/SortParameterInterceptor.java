package vip.eladmin.common.config.web;

import vip.eladmin.common.annotation.AllowedSortFields;
import vip.eladmin.common.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.SortHandlerMethodArgumentResolver;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/** 在 MVC 解析 Pageable 和 Sort 前限制客户端提供的排序参数。 */
final class SortParameterInterceptor implements HandlerInterceptor {

    private static final int MAX_SORT_FIELDS = 16;
    private static final int MAX_SORT_EXPRESSION_LENGTH = 256;
    private static final Pattern SORT_EXPRESSION = Pattern.compile("[A-Za-z_][A-Za-z0-9_.]*(,[A-Za-z_][A-Za-z0-9_.]*)*");

    private final String sortParameter;
    private final Supplier<SortHandlerMethodArgumentResolver> sortResolver;

    SortParameterInterceptor(String sortParameter, Supplier<SortHandlerMethodArgumentResolver> sortResolver) {
        this.sortParameter = sortParameter;
        this.sortResolver = sortResolver;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (handler instanceof HandlerMethod) {
            for (MethodParameter parameter : ((HandlerMethod) handler).getMethodParameters()) {
                Class<?> type = parameter.getParameterType();
                if (Pageable.class.isAssignableFrom(type) || Sort.class.isAssignableFrom(type)) {
                    Qualifier qualifier = parameter.getParameterAnnotation(Qualifier.class);
                    String parameterName = qualifier != null && StringUtils.hasLength(qualifier.value())
                            ? qualifier.value() + "_" + sortParameter : sortParameter;
                    if (validateExpressions(request.getParameterValues(parameterName))) {
                        validateSort(parameter, new ServletWebRequest(request, response));
                    }
                }
            }
        }
        return true;
    }

    private boolean validateExpressions(String[] expressions) {
        if (expressions == null) {
            return false;
        }
        if (expressions.length > MAX_SORT_FIELDS) {
            throw new BadRequestException("排序字段过多，最多允许 16 个");
        }
        boolean hasSort = false;
        // 每组最多额外包含方向和 IgnoreCase，先限制传给 Spring Data 的参数量。
        int remainingTokens = MAX_SORT_FIELDS + 2 * expressions.length;
        for (String expression : expressions) {
            if (expression.length() > MAX_SORT_EXPRESSION_LENGTH) {
                throw new BadRequestException("排序参数过长");
            }
            if (!StringUtils.hasText(expression)) {
                continue;
            }
            if (!SORT_EXPRESSION.matcher(expression).matches()) {
                throw new BadRequestException("排序参数格式不正确");
            }
            remainingTokens -= 1 + (int) expression.chars().filter(character -> character == ',').count();
            if (remainingTokens < 0) {
                throw new BadRequestException("排序字段过多，最多允许 16 个");
            }
            hasSort = true;
        }
        return hasSort;
    }

    private void validateSort(MethodParameter parameter, ServletWebRequest request) {
        AllowedSortFields allowed = parameter.getParameterAnnotation(AllowedSortFields.class);
        if (allowed == null) {
            throw new BadRequestException("当前接口不支持指定排序字段");
        }

        Sort sort = sortResolver.get().resolveArgument(parameter, null, request, null);
        List<String> fields = Arrays.asList(allowed.value());
        int count = 0;
        for (Sort.Order order : sort) {
            if (++count > MAX_SORT_FIELDS) {
                throw new BadRequestException("排序字段过多，最多允许 16 个");
            }
            if (!fields.contains(order.getProperty())) {
                throw new BadRequestException("当前接口不支持该排序字段");
            }
        }
        if (count == 0) {
            throw new BadRequestException("请指定排序字段");
        }
    }
}
