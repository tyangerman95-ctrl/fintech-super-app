package com.fintech.notification.preference;

import com.fintech.notification.delivery.Channel;
import java.util.Set;

public record Preferences(String locale, Set<Channel> channels) {
}
