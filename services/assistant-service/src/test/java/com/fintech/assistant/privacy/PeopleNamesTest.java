package com.fintech.assistant.privacy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PeopleNamesTest {

    private static final List<String> MANY_PEOPLE = List.of("Alice S.", "Bob B.", "GERMAN T.", "Anna K.", "Maria P.",
            "Ivan I.", "Olga S.", "Dana A.", "Aigerim S.", "Nurlan B.", "Yerlan K.", "Askar M.", "Sam W.", "Tom H.",
            "Dan R.", "Kate L.", "Max V.", "Ali N.", "Eva G.", "Mira D.", "Timur O.", "Ilya Z.", "Roman F.",
            "Айгүл Б.", "Сергей В.", "Юлия Ч.", "Vera E.", "Mark T.", "May C.", "Saule J.", "Asel D.", "Nikita P.");

    @ParameterizedTest
    @CsvSource({
            "Bob B., бобу", "Bob B., Боба", "Bob B., бобом", "Bob B., Bob", "Bob B., BOB", "Bob B., Бобқа",
            "Alice S., Алисе", "Alice S., алису", "Alice S., Alice", "Alice S., Алисаға",
            "GERMAN T., Герману", "GERMAN T., германом", "Aigerim S., Айгерим", "Aigerim S., Айгерімге",
            "Yerlan K., Ерлану", "Yerlan K., Ерланға", "Nurlan B., нурлана", "Zhanna K., Жанне", "Dzhon K., Джону",
            "Sergey V., Сергею", "Sergei V., Сергея", "Maria P., Марии", "Мария П., Maria", "Ilya Z., Илье",
            "Yulia K., Юлии", "Айгүл Б., Aigul", "Askar M., Асқарға"
    })
    void recognisesANameInAnotherCaseOrAlphabet(String person, String written) {
        assertThat(mask("Сколько я перевёл " + written + "?", person)).isEqualTo("Сколько я перевёл person-1?");
    }

    @Test
    void takesTheSurnameIntoAccount() {
        assertThat(mask("Сколько Bob B. и бобу б. в мае", "Bob B.")).isEqualTo("Сколько person-1 и person-1 в мае");
        assertThat(mask("Бобу Брауну в мае", "Bob B.")).isEqualTo("person-1 в мае");
        assertThat(mask("Айгерим Шакировой", "Aigerim S.")).isEqualTo("person-1");
        assertThat(mask("Бобу К.", "Bob B.")).isEqualTo("Бобу К.");
        assertThat(mask("Бобу Кларку", "Bob B.", "Bob K.")).isEqualTo("person-1");
        assertThat(mask("Бобу", "Bob B.", "Bob K.", "Carol C.")).isEqualTo("person-1, person-2");
    }

    @Test
    void keepsTheNumberOfAKnownPerson() {
        Aliases aliases = new Aliases();
        aliases.of(AliasKind.PERSON, "Carol C.");
        aliases.of(AliasKind.PERSON, "Bob B.");

        assertThat(PeopleNames.mask("А бобу? А person-1?", List.of("Bob B.", "Person P."), aliases))
                .isEqualTo("А person-2? А person-1?");
        assertThat(aliases.values()).hasSize(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "сколько у меня денег на всех счетах", "сколько я сам перевёл в мае и в марте", "кому я больше всего перевёл",
            "что с моим заказом и когда он будет", "какие были последние операции на этой неделе", "а до этого",
            "сколько мне пришло и от кого", "сколько дано в долг тому же человеку", "на что я трачу больше всего",
            "покажи расходы за июнь, июль и август", "хватит ли мне денег на чайник", "мира и веры всем, или нет",
            "менде қанша ақша бар", "осы айда қанша аудардым", "маған қанша түсті және кімнен", "соңғы операциялар",
            "тапсырысым қайда", "кімге көбірек аудардым", "мамыр айында қанша жұмсадым",
            "how much did i spend in may and in march", "will i have any money left", "where is my order",
            "who sent me the most this month", "what is my balance and can i pay for it"
    })
    void leavesOrdinaryWords(String question) {
        assertThat(mask(question, MANY_PEOPLE.toArray(String[]::new))).isEqualTo(question);
    }

    private static String mask(String text, String... people) {
        return PeopleNames.mask(text, List.of(people), new Aliases());
    }
}
