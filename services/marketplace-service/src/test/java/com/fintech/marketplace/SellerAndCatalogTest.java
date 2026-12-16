package com.fintech.marketplace;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.fintech.security.test.TestIdentityProvider;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class SellerAndCatalogTest extends MarketplaceIntegrationTest {

    @Test
    void healthAndApiDocsArePublicAndEverythingElseNeedsAUserToken() {
        assertThat(getWithToken(null, "/actuator/health").text("status")).isEqualTo("UP");
        assertThat(getWithToken(null, "/v3/api-docs").body().get("paths").has("/v1/orders")).isTrue();
        assertThat(getWithToken(null, "/v1/products").status()).isEqualTo(401);
        assertThat(getWithToken(TestIdentityProvider.userToken("user-1", "fintech-api", "bank-service"),
                "/v1/products").status()).isEqualTo(401);
    }

    @Test
    void registersASellerOnce() {
        Shop shop = openShop();

        ApiResponse me = getJson(shop.owner(), "/v1/sellers/me");
        assertThat(me.status()).isEqualTo(200);
        assertThat(me.text("shopName")).isEqualTo("Tea House");
        assertThat(me.text("payoutAccountId")).isEqualTo(shop.payoutAccount().toString());
        assertThat(me.body().has("escrowAccountId")).isFalse();
        assertThat(postJson(shop.owner(), "/v1/sellers",
                Map.of("shopName", "Second", "payoutAccountId", shop.payoutAccount())).status()).isEqualTo(409);
    }

    @Test
    void payoutAccountMustBeAnExistingCustomerAccount() {
        UUID systemAccount = UUID.randomUUID();
        UUID unknownAccount = UUID.randomUUID();
        stubAccount(systemAccount, "SYSTEM");
        ACCOUNTS.stubFor(WireMock.get("/v1/accounts/" + unknownAccount).willReturn(problem(404, "Account not found")));

        assertThat(register(systemAccount).status()).isEqualTo(422);
        assertThat(register(unknownAccount).status()).isEqualTo(422);
    }

    @Test
    void registrationCanBeRepeatedWhenAccountsIsBack() {
        User user = newUser();
        UUID payoutAccount = UUID.randomUUID();
        Map<String, Object> request = Map.of("shopName", "Tea House", "payoutAccountId", payoutAccount);
        String key = UUID.randomUUID().toString();
        ACCOUNTS.stubFor(WireMock.get("/v1/accounts/" + payoutAccount).willReturn(problem(503, "Unavailable")));

        assertThat(postJson(user, "/v1/sellers", request, key).status()).isEqualTo(503);

        stubAccount(payoutAccount, "CUSTOMER");
        stubOpenAccount("marketplace-settlement-" + CURRENCY, SETTLEMENT_ACCOUNT, "SYSTEM");
        stubOpenAccount("marketplace-escrow-" + user.id() + "-" + CURRENCY, UUID.randomUUID(), "CUSTOMER");
        assertThat(postJson(user, "/v1/sellers", request, key).status()).isEqualTo(201);
    }

    @Test
    void onlySellersAddProducts() {
        Map<String, Object> product = Map.of("title", "Tea", "price", 1_000, "stock", 1);

        assertThat(postJson(newUser(), "/v1/products", product).status()).isEqualTo(403);
        assertThat(postJson(openShop().owner(), "/v1/products", Map.of("title", "Tea", "price", 0, "stock", 1))
                .status()).isEqualTo(400);
    }

    @Test
    void catalogIsPagedNewestFirst() {
        Shop shop = openShop();
        UUID older = addProduct(shop, 1_000, 1);
        UUID newer = addProduct(shop, 2_000, 1);

        JsonNode first = getJson(newUser(), "/v1/products?limit=1").body();
        JsonNode second = getJson(newUser(), "/v1/products?limit=1&before=" + first.get("nextBefore").asString())
                .body();

        assertThat(first.get("products").get(0).get("id").asString()).isEqualTo(newer.toString());
        assertThat(first.get("products").get(0).get("shopName").asString()).isEqualTo("Tea House");
        assertThat(second.get("products").get(0).get("id").asString()).isEqualTo(older.toString());
        assertThat(getJson(newUser(), "/v1/products/" + older).body().get("price").asLong()).isEqualTo(1_000);
        assertThat(getJson(newUser(), "/v1/products/" + UUID.randomUUID()).status()).isEqualTo(404);
    }

    @Test
    void sellersPageThroughTheirOwnProductsOnly() {
        Shop shop = openShop();
        UUID older = addProduct(shop, 1_000, 1);
        UUID newer = addProduct(shop, 2_000, 1);
        addProduct(openShop(), 3_000, 1);

        JsonNode first = getJson(shop.owner(), "/v1/sellers/me/products?limit=1").body();
        JsonNode rest = getJson(shop.owner(), "/v1/sellers/me/products?before=" + first.get("nextBefore").asString())
                .body();

        assertThat(first.get("products").get(0).get("id").asString()).isEqualTo(newer.toString());
        assertThat(rest.get("products")).hasSize(1);
        assertThat(rest.get("products").get(0).get("id").asString()).isEqualTo(older.toString());
        assertThat(rest.get("nextBefore").isNull()).isTrue();
        assertThat(getJson(newUser(), "/v1/sellers/me/products").status()).isEqualTo(403);
    }

    private ApiResponse register(UUID payoutAccountId) {
        return postJson(newUser(), "/v1/sellers",
                Map.of("shopName", "Tea House", "payoutAccountId", payoutAccountId));
    }
}
