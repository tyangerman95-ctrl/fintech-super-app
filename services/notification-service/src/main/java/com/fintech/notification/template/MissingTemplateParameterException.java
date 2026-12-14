package com.fintech.notification.template;

class MissingTemplateParameterException extends IllegalArgumentException {

    MissingTemplateParameterException(String template, String parameter) {
        super("Template " + template + " needs parameter " + parameter);
    }
}
