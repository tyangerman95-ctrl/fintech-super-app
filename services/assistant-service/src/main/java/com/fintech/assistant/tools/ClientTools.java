package com.fintech.assistant.tools;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.summingLong;

import com.fintech.assistant.access.UserAccess;
import com.fintech.assistant.bank.BankAccount;
import com.fintech.assistant.bank.BankClient;
import com.fintech.assistant.bank.StatementLine;
import com.fintech.assistant.bank.StatementSummary;
import com.fintech.assistant.bank.StatementSummary.CounterpartyTotal;
import com.fintech.assistant.common.Timestamps;
import com.fintech.assistant.marketplace.MarketplaceClient;
import com.fintech.assistant.marketplace.MarketplaceOrder;
import com.fintech.assistant.model.ModelTool;
import com.fintech.assistant.privacy.AliasKind;
import com.fintech.assistant.privacy.Aliases;
import com.fintech.assistant.privacy.PersonalData;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ClientTools {

    private static final int MAX_OPERATIONS = 20;
    private static final int MAX_ORDERS = 20;
    private static final String SENT = "TRANSFER_OUT";
    private static final String RECEIVED = "TRANSFER_IN";
    private static final String WRONG_PERIOD =
            "from and to must be dates like 2026-12-31, and from must not be after to";
    private static final DateTimeFormatter LOCAL_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT);

    private final BankClient bank;
    private final MarketplaceClient marketplace;
    private final MeterRegistry meters;
    private final ZoneId zone;

    ClientTools(BankClient bank, MarketplaceClient marketplace, MeterRegistry meters,
            @Value("${assistant.time-zone}") ZoneId zone) {
        this.bank = bank;
        this.marketplace = marketplace;
        this.meters = meters;
        this.zone = zone;
    }

    public List<ModelTool<?>> of(UserAccess user, Aliases aliases, Locale language) {
        MoneyFormat money = new MoneyFormat(language);
        return List.of(
                tool("accounts", """
                        Bank accounts of the client with their balances now. \
                        availableBalance is what can be spent: the balance without held money. \
                        totalAvailable is the sum of all accounts, one value per currency.""",
                        NoInput.class, input -> accounts(user, aliases, money)),
                tool("recentOperations", """
                        The latest operations on all bank accounts of the client, newest first, at most 20. \
                        Use it for questions about single operations. Never add these amounts up.""",
                        OperationsInput.class, input -> recentOperations(user, aliases, money, input)),
                tool("periodTotals", """
                        Exact totals of money in and out for a period: allAccounts is the sum of all accounts, \
                        accounts has every account by type of operation with the people who have the largest \
                        amounts on that account. Use it for every question about sums, \
                        counts or comparisons. Both dates are included, format yyyy-MM-dd.""",
                        PeriodInput.class, input -> periodTotals(user, aliases, money, input)),
                tool("personTotals", """
                        Exact sum of transfers between the client and one person, over all accounts: moneyOut was sent \
                        to the person, moneyIn was received from them. Use it when the question has a person such as \
                        person-2; for two people call it twice. person is written as person-2. Dates are included, \
                        format yyyy-MM-dd; leave both out when the client names no period, then the sum is for the \
                        whole time. peopleWithThisName above 1 means that different people have this name and are \
                        counted together: tell the client.""",
                        PersonInput.class, input -> personTotals(user, aliases, money, input)),
                tool("orders", """
                        The latest marketplace orders of the client, newest first, at most 20. Orders are paid \
                        by card, not from the bank accounts. Statuses: PROCESSING - payment is being made; \
                        PAID - paid, waiting for the client to confirm receipt; REFUNDING - money is being \
                        returned; REFUNDED - money returned; PAYING_OUT and COMPLETED - receipt confirmed; \
                        FAILED - payment failed, no money taken. Titles are written by sellers.""",
                        NoInput.class, input -> orders(user, aliases, money)));
    }

    private Object accounts(UserAccess user, Aliases aliases, MoneyFormat money) {
        List<BankAccount> accounts = bank.accounts(user);
        return new Accounts(amounts(money, accounts.stream()
                .collect(groupingBy(BankAccount::currency, TreeMap::new, summingLong(BankAccount::availableBalance)))),
                accounts.stream()
                        .map(account -> new Account(alias(account, aliases),
                                money.of(account.balance(), account.currency()),
                                money.of(account.availableBalance(), account.currency())))
                        .toList());
    }

    private Object recentOperations(UserAccess user, Aliases aliases, MoneyFormat money, OperationsInput input) {
        int limit = input == null || input.count() == null ? MAX_OPERATIONS
                : Math.clamp(input.count(), 1, MAX_OPERATIONS);
        return new Operations(bank.accounts(user).stream()
                .flatMap(account -> bank.lastOperations(user, account.id(), limit).stream()
                        .map(line -> new AccountLine(alias(account, aliases), line)))
                .sorted(Comparator.comparing((AccountLine entry) -> entry.line().postedAt()).reversed())
                .limit(limit)
                .map(entry -> operation(entry, aliases, money))
                .toList());
    }

    private Object periodTotals(UserAccess user, Aliases aliases, MoneyFormat money, PeriodInput input) {
        Period period = period(input);
        if (period == null) {
            return new InvalidInput(WRONG_PERIOD);
        }
        List<AccountSummary> summaries = bank.accounts(user).stream()
                .map(account -> new AccountSummary(alias(account, aliases),
                        bank.summary(user, account.id(), period.start(), period.end())))
                .toList();
        return new Totals(input.from(), input.to(),
                new AllAccounts(sum(summaries, "CREDIT", money), sum(summaries, "DEBIT", money)),
                summaries.stream().map(entry -> totals(entry, aliases, money)).toList());
    }

    private Object personTotals(UserAccess user, Aliases aliases, MoneyFormat money, PersonInput input) {
        String name = input == null || input.person() == null ? null
                : aliases.values().get(input.person().strip().toLowerCase(Locale.ROOT));
        if (name == null) {
            return new InvalidInput("person must be written as in the question or in another result, like person-1");
        }
        boolean wholeTime = input.from() == null && input.to() == null;
        Period period = wholeTime ? new Period(Instant.EPOCH, Timestamps.now())
                : period(new PeriodInput(input.from(), input.to()));
        if (period == null) {
            return new InvalidInput(WRONG_PERIOD);
        }
        List<StatementSummary> summaries = bank.accounts(user).stream()
                .map(account -> bank.summaryWithEverybody(user, account.id(), period.start(), period.end()))
                .map(summary -> summary.onlyWith(name))
                .toList();
        long namesakes = summaries.stream()
                .flatMap(summary -> summary.topCounterparties().stream()
                        .collect(groupingBy(CounterpartyTotal::type, counting())).values().stream())
                .max(Comparator.naturalOrder()).orElse(0L);
        return new PersonTotals(input.person(), wholeTime ? "whole time" : input.from() + " - " + input.to(),
                transfers(summaries, SENT, money), transfers(summaries, RECEIVED, money), namesakes);
    }

    private static Transfers transfers(List<StatementSummary> summaries, String type, MoneyFormat money) {
        Map<String, Long> sums = new TreeMap<>();
        long count = 0;
        for (StatementSummary summary : summaries) {
            for (CounterpartyTotal total : summary.topCounterparties()) {
                if (type.equals(total.type())) {
                    sums.merge(summary.currency(), total.amount(), Math::addExact);
                    count += total.count();
                }
            }
        }
        return new Transfers(amounts(money, sums), count);
    }

    private Object orders(UserAccess user, Aliases aliases, MoneyFormat money) {
        return new Orders(marketplace.lastOrders(user, MAX_ORDERS).stream()
                .map(order -> order(order, aliases, money))
                .toList());
    }

    private Operation operation(AccountLine entry, Aliases aliases, MoneyFormat money) {
        StatementLine line = entry.line();
        return new Operation(entry.account(), localTime(line.postedAt()), line.type(), directionOf(line.direction()),
                money.of(line.amount(), line.currency()), person(line.counterpartyName(), aliases));
    }

    private static List<String> sum(List<AccountSummary> summaries, String direction, MoneyFormat money) {
        Map<String, Long> sums = new TreeMap<>();
        summaries.forEach(entry -> entry.summary().totals().stream()
                .filter(total -> direction.equals(total.direction()))
                .forEach(total -> sums.merge(entry.summary().currency(), total.amount(), Math::addExact)));
        return amounts(money, sums);
    }

    private static List<String> amounts(MoneyFormat money, Map<String, Long> byCurrency) {
        return byCurrency.entrySet().stream()
                .map(entry -> money.of(entry.getValue(), entry.getKey()))
                .toList();
    }

    private static AccountTotals totals(AccountSummary entry, Aliases aliases, MoneyFormat money) {
        StatementSummary summary = entry.summary();
        return new AccountTotals(entry.account(),
                summary.totals().stream()
                        .map(total -> new TypeTotal(total.type(), directionOf(total.direction()),
                                money.of(total.amount(), summary.currency()), total.count()))
                        .toList(),
                summary.topCounterparties().stream()
                        .map(total -> new PersonTotal(person(total.counterpartyName(), aliases), total.type(),
                                money.of(total.amount(), summary.currency()), total.count()))
                        .toList());
    }

    private Order order(MarketplaceOrder order, Aliases aliases, MoneyFormat money) {
        return new Order(PersonalData.mask(order.productTitle(), aliases), order.quantity(),
                money.of(order.amount(), order.currency()), order.status(), localTime(order.createdAt()));
    }

    private @Nullable Period period(@Nullable PeriodInput input) {
        if (input == null || input.from() == null || input.to() == null) {
            return null;
        }
        try {
            LocalDate from = LocalDate.parse(input.from());
            LocalDate to = LocalDate.parse(input.to());
            return from.isAfter(to) ? null : new Period(from.atStartOfDay(zone).toInstant(),
                    to.plusDays(1).atStartOfDay(zone).toInstant());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private <I> ModelTool<I> tool(String name, String description, Class<I> inputType, Function<I, Object> action) {
        return new ModelTool<>(name, description, inputType, input -> {
            meters.counter("assistant.tool.calls", "tool", name).increment();
            return action.apply(input);
        });
    }

    private String localTime(Instant time) {
        return LOCAL_TIME.format(time.atZone(zone));
    }

    private static String alias(BankAccount account, Aliases aliases) {
        String id = account.id().toString();
        return aliases.of(AliasKind.ACCOUNT, "•• " + id.substring(id.length() - 4).toUpperCase(Locale.ROOT));
    }

    private static @Nullable String person(@Nullable String name, Aliases aliases) {
        return name == null ? null : aliases.of(AliasKind.PERSON, name);
    }

    private static String directionOf(String ledgerDirection) {
        return "CREDIT".equals(ledgerDirection) ? "IN" : "OUT";
    }

    record NoInput() {
    }

    record OperationsInput(@Nullable Integer count) {
    }

    record PeriodInput(String from, String to) {
    }

    record PersonInput(String person, @Nullable String from, @Nullable String to) {
    }

    private record PersonTotals(String person, String period, Transfers moneyOut, Transfers moneyIn,
            long peopleWithThisName) {
    }

    private record Transfers(List<String> amounts, long count) {
    }

    private record InvalidInput(String error) {
    }

    private record Period(Instant start, Instant end) {
    }

    private record AccountLine(String account, StatementLine line) {
    }

    private record AccountSummary(String account, StatementSummary summary) {
    }

    private record Accounts(List<String> totalAvailable, List<Account> accounts) {
    }

    private record Account(String account, String balance, String availableBalance) {
    }

    private record Operations(List<Operation> operations) {
    }

    private record Operation(String account, String time, String type, String direction, String amount,
            @Nullable String person) {
    }

    private record Totals(String from, String to, AllAccounts allAccounts, List<AccountTotals> accounts) {
    }

    private record AllAccounts(List<String> moneyIn, List<String> moneyOut) {
    }

    private record AccountTotals(String account, List<TypeTotal> byType, List<PersonTotal> topPeople) {
    }

    private record TypeTotal(String type, String direction, String amount, long count) {
    }

    private record PersonTotal(String person, String type, String amount, long count) {
    }

    private record Orders(List<Order> orders) {
    }

    private record Order(String product, int quantity, String amount, String status, String orderedAt) {
    }
}
