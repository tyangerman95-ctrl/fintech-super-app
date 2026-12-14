package com.fintech.notification.preference;

import com.fintech.notification.common.Timestamps;
import com.fintech.notification.delivery.Channel;
import com.fintech.notification.template.Templates;
import java.util.EnumSet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PreferenceService {

    private final PreferenceRepository preferences;
    private final Templates templates;

    PreferenceService(PreferenceRepository preferences, Templates templates) {
        this.preferences = preferences;
        this.templates = templates;
    }

    @Transactional(readOnly = true)
    public Preferences of(String userId) {
        return preferences.find(userId)
                .orElseGet(() -> new Preferences(templates.defaultLocale(), EnumSet.of(Channel.PUSH)));
    }

    @Transactional
    Preferences update(String userId, PreferencesRequest request) {
        Preferences updated = new Preferences(request.locale(), request.channels().isEmpty()
                ? EnumSet.noneOf(Channel.class) : EnumSet.copyOf(request.channels()));
        preferences.save(userId, updated, Timestamps.now());
        return updated;
    }
}
