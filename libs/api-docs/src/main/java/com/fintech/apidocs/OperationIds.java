package com.fintech.apidocs;

import java.lang.reflect.Method;
import org.springframework.util.StringUtils;

final class OperationIds {

    private static final String SUFFIX = "Controller";

    private OperationIds() {
    }

    static String of(Class<?> controller, Method method) {
        String name = controller.getSimpleName();
        String feature = name.endsWith(SUFFIX) ? name.substring(0, name.length() - SUFFIX.length()) : name;
        return StringUtils.uncapitalize(feature) + StringUtils.capitalize(method.getName());
    }
}
