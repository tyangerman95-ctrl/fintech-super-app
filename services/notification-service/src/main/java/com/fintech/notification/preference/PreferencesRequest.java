package com.fintech.notification.preference;

import com.fintech.notification.delivery.Channel;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.Set;

record PreferencesRequest(@NotNull @Pattern(regexp = "ru|kk|en") String locale, @NotNull Set<Channel> channels) {
}
