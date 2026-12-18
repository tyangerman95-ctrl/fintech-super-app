package com.fintech.assistant.privacy;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class PeopleNames {

    private static final Pattern WORD = Pattern.compile(
            "(?<![\\p{L}\\d-])(\\p{L}{2,}+(?:-\\p{L}{2,}+)*+)(?!-?\\d)(?:\\s+(?:(\\p{L})\\.|(\\p{Lu})\\p{L}++))?");
    private static final Pattern DISPLAY_NAME = Pattern.compile("(.+) (\\p{L})\\.");
    private static final int MOST_NAMESAKES = 5;
    private static final Set<String> MONTHS = Set.of(
            "май", "мая", "маю", "мае", "маем", "март", "марта", "марту", "марте", "мартом",
            "июнь", "июня", "июню", "июне", "июль", "июля", "июлю", "июле", "мамыр", "ай", "айда", "айдан",
            "айға", "айдың", "айды", "april", "may", "june", "july", "august");
    private static final Set<String> ORDINARY_WORDS = Set.of(
            "или", "тому", "том", "мир", "мира", "миру", "мире", "вера", "веры", "вере", "веру",
            "слава", "славы", "марка", "марки", "марку", "роза", "розы", "розу", "лев", "кости", "ана", "анаға",
            "надежда", "надежду", "любовь", "кеше", "саны", "сана", "сам", "сама", "сами", "саму",
            "дан", "дана", "дано", "даны",
            "any", "will", "bill", "mark", "grant", "rich", "art", "hope", "rose", "joy", "grace", "frank");

    private PeopleNames() {
    }

    public static String mask(String text, Collection<String> people, Aliases aliases) {
        StringBuilder masked = new StringBuilder();
        Matcher word = WORD.matcher(text);
        int done = 0;
        while (word.find(done)) {
            List<String> meant = meantBy(word, people);
            masked.append(text, done, word.start())
                    .append(meant.isEmpty() ? word.group(1) : aliasesOf(meant, aliases));
            done = meant.isEmpty() ? word.end(1) : word.end();
        }
        return masked.append(text, done, text.length()).toString();
    }

    private static List<String> meantBy(MatchResult word, Collection<String> people) {
        String initial = word.group(2) == null ? word.group(3) : word.group(2);
        return people.stream()
                .distinct()
                .filter(person -> isNamed(word.group(1), person))
                .filter(person -> initial == null || hasInitial(person, initial))
                .limit(MOST_NAMESAKES)
                .toList();
    }

    private static String aliasesOf(List<String> people, Aliases aliases) {
        return people.stream()
                .map(person -> aliases.of(AliasKind.PERSON, person))
                .collect(Collectors.joining(", "));
    }

    private static boolean isNamed(String word, String person) {
        if (isOrdinary(word)) {
            return false;
        }
        Matcher name = DISPLAY_NAME.matcher(person);
        List<String> firstNames = Arrays.asList((name.matches() ? name.group(1) : person).split("[\\s-]+"));
        return Arrays.stream(word.split("-"))
                .allMatch(part -> firstNames.stream().anyMatch(firstName -> NameSound.isFormOf(part, firstName)));
    }

    private static boolean isOrdinary(String word) {
        String lower = word.toLowerCase(Locale.ROOT);
        return MONTHS.contains(lower) || (ORDINARY_WORDS.contains(lower) && word.equals(lower));
    }

    private static boolean hasInitial(String person, String initial) {
        Matcher name = DISPLAY_NAME.matcher(person);
        return name.matches() && NameSound.mayStartAlike(initial, name.group(2));
    }
}
