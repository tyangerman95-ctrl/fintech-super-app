package com.fintech.assistant.tools;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.summingLong;

import com.fintech.assistant.access.UserAccess;
import com.fintech.assistant.bank.BankAccount;
import com.fintech.assistant.bank.BankClient;
import com.fintech.assistant.bank.StatementLine;
import com.fintech.assistant.bank.StatementSummary;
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

    public List<ModelTool<?>> of(UserAccess user, Aliases aliases) {
        return List.of(
                tool("accounts", """
                        Bank accounts of the client with their balances now. \
                        availableBalance is what can be spent: the balance without held money. \
                        totalAvailable is the sum of all accounts, one value per currency.""",
                        NoInput.class, input -> accounts(user, aliases)),
                tool("recentOperations", """
                        The latest operations on all bank accounts of the client, newest first, at most 20. \
                        Use it for questions about single operations. Never add these amounts up.""",
                        OperationsInput.class, input -> recentOperations(user, aliases, input)),
                tool("periodTotals", """
                        Exact totals of money in and out for a period: allAccounts is the sum of all accounts, \
                        accounts has every account by type of operation with the people who have the largest \
                        amounts on that account. Use it for every question about sums, \
                        counts or comparisons. Both dates are included, format yyyy-MM-dd.""",
                        PeriodInput.class, input -> periodTotals(user, aliases, input)),
                tool("orders", """
                        The latest marketplace orders of the client, newest first, at most 20. Orders are paid \
                        by card, not from the bank accounts. Statuses: PROCESSING - payment is being made; \
                        PAID - paid, waiting for the client to confirm receipt; REFUNDING - money is being \
                        returned; REFUNDED - money returned; PAYING_OUT and COMPLETED - receipt confirmed; \
                        FAILED - payment failed, no money taken. Titles are written by sellers.""",
                        NoInput.class, input -> orders(user, aliases)));
    }

    private Object accounts(UserAccess user, Aliases aliases) {
        List<BankAccount> accounts = bank.accounts(user);
        return new Accounts(amounts(accounts.stream()
                .collect(groupingBy(BankAccount::currency, TreeMap::new, summingLong(BankAccount::availableBalance)))),
                accounts.stream()
                        .map(account -> new Account(alias(account, aliases),
                                MoneyAmount.of(account.balance(), account.currency()),
                                MoneyAmount.of(account.availableBalance(), account.currency())))
                        .toList());
    }

    private Object recentOperations(UserAccess user, Aliases aliases, OperationsInput input) {
        int limit = input == null || input.count() == null ? MAX_OPERATIONS
                : Math.clamp(input.count(), 1, MAX_OPERATIONS);
        return new Operations(bank.accounts(user).stream()
                .flatMap(account -> bank.lastOperations(user, account.id(), limit).stream()
                        .map(line -> new AccountLine(alias(account, aliases), line)))
                .sorted(Comparator.comparing((AccountLine entry) -> entry.line().postedAt()).reversed())
                .limit(limit)
                .map(entry -> operation(entry, aliases))
                .toList());
    }

    private Object periodTotals(UserAccess user, Aliases aliases, PeriodInput input) {
        Period period = period(input);
        if (period == null) {
            return new InvalidInput("from and to must be dates like 2026-12-31, and from must not be after to");
        }
        List<AccountSummary> summaries = bank.accounts(user).stream()
                .map(account -> new AccountSummary(alias(account, aliases),
                        bank.summary(user, account.id(), period.start(), period.end())))
                .toList();
        return new Totals(input.from(), input.to(),
                new AllAccounts(sum(summaries, "CREDIT"), sum(summaries, "DEBIT")),
                summaries.stream().map(entry -> totals(entry.account(), entry.summary(), aliases)).toList());
    }

    private Object orders(UserAccess user, Aliases aliases) {
        return new Orders(marketplace.lastOrders(user, MAX_ORDERS).stream()
                .map(order -> order(order, aliases))
                .toList());
    }

    private Operation operation(AccountLine entry, Aliases aliases) {
        StatementLine line = entry.line();
        return new Operation(entry.account(), localTime(line.postedAt()), line.type(), directionOf(line.direction()),
                MoneyAmount.of(line.amount(), line.currency()), person(line.counterpartyName(), aliases));
    }

    private static List<String> sum(List<AccountSummary> summaries, String direction) {
        Map<String, Long> sums = new TreeMap<>();
        summaries.forEach(entry -> entry.summary().totals().stream()
                .filter(total -> direction.equals(total.direction()))
                .forEach(total -> sums.merge(entry.summary().currency(), total.amount(), Math::addExact)));
        return amounts(sums);
    }

    private static List<String> amounts(Map<String, Long> byCurrency) {
        return byCurrency.entrySet().stream()
                .map(entry -> MoneyAmount.of(entry.getValue(), entry.getKey()))
                .toList();
    }

    private static AccountTotals totals(String account, StatementSummary summary, Aliases aliases) {
        return new AccountTotals(account,
                summary.totals().stream()
                        .map(total -> new TypeTotal(total.type(), directionOf(total.direction()),
                                MoneyAmount.of(total.amount(), summary.currency()), total.count()))
                        .toList(),
                summary.topCounterparties().stream()
                        .map(total -> new PersonTotal(person(total.counterpartyName(), aliases), total.type(),
                                MoneyAmount.of(total.amount(), summary.currency()), total.count()))
                        .toList());
    }

    private Order order(MarketplaceOrder order, Aliases aliases) {
        return new Order(PersonalData.mask(order.productTitle(), aliases), order.quantity(),
                MoneyAmount.of(order.amount(), order.currency()), order.status(), localTime(order.createdAt()));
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
