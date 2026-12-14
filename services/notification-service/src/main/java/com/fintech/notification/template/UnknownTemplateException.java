package com.fintech.notification.template;

class UnknownTemplateException extends IllegalArgumentException {

    UnknownTemplateException(String template) {
        super("Unknown notification template " + template);
    }
}
