package com.guicedee.wasi.server;

import com.guicedee.health.HealthOptions;
import com.guicedee.servlets.swaggerui.SwaggerUIRegistration;
import com.guicedee.vertx.graphql.GraphQLOptions;
import graphql.GraphQL;
import graphql.schema.idl.RuntimeWiring;
import graphql.schema.idl.SchemaGenerator;
import graphql.schema.idl.SchemaParser;
import io.vertx.core.http.Cookie;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.handler.BodyHandler;
import java.util.Map;
import io.vertx.core.Vertx;
import io.vertx.ext.auth.JWTOptions;
import io.vertx.ext.auth.PubSecKeyOptions;
import io.vertx.ext.auth.authentication.TokenCredentials;
import io.vertx.ext.auth.jwt.JWTAuth;
import io.vertx.ext.auth.jwt.JWTAuthOptions;
import com.guicedee.microprofile.jwt.VertxJsonWebToken;
import com.guicedee.guicedservlets.openapi.services.IGuicedSwaggerConfiguration;
import io.swagger.v3.oas.integration.SwaggerConfiguration;
import io.swagger.v3.oas.models.OpenAPI;
import tools.jackson.databind.json.JsonMapper;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

@HealthOptions
final class ServiceRoutes {
    private final AtomicBoolean ready = new AtomicBoolean(true);
    private final AtomicInteger received = new AtomicInteger();


    void register(Router router, Vertx vertx) {
        byte[] key = new byte[32];
        new java.security.SecureRandom().nextBytes(key);
        var auth = JWTAuth.create(vertx, new JWTAuthOptions().addPubSecKey(new PubSecKeyOptions()
                .setAlgorithm("HS256").setBuffer(java.util.Base64.getEncoder().encodeToString(key))));
        var types = new SchemaParser().parse("type Query { item(name: String!): Item! } type Item { name: String!, enabled: Boolean! }");
        var wiring = RuntimeWiring.newRuntimeWiring().type("Query", type -> type.dataFetcher("item",
                env -> Map.of("name", env.<String>getArgument("name"), "enabled", true))).build();
        var graphql = GraphQL.newGraphQL(new SchemaGenerator().makeExecutableSchema(types, wiring)).build();
        router.post(new GraphQLOptions().getHttpPath()).handler(BodyHandler.create(false).setBodyLimit(4096)).handler(ctx -> {
            var input = ctx.body().asJsonObject();
            graphql.executeAsync(query -> query.query(input.getString("query")).variables(input.getJsonObject("variables").getMap()))
                    .whenComplete((result, failure) -> {
                        if (failure != null) ctx.fail(failure);
                        else ctx.json(new JsonObject(result.toSpecification()));
                    });
        });
        var path = ServiceRoutes.class.getAnnotation(HealthOptions.class).readinessPath();
        router.get(path).handler(ctx -> {
            ctx.response().setStatusCode(ready.get() ? 200 : 503);
            ctx.json(new JsonObject().put("status", ready.get() ? "UP" : "DOWN"));
        });
        router.post("/fixture/readiness/:state").handler(ctx -> {
            ready.set("up".equals(ctx.pathParam("state")));
            ctx.response().setStatusCode(204).end();
        });
        try (var stream = ServiceRoutes.class.getResourceAsStream("/browser-openapi.json")) {
            var bytes = stream.readAllBytes();
            var model = JsonMapper.builder().build().readValue(bytes, OpenAPI.class);
            IGuicedSwaggerConfiguration selection = config -> new SwaggerConfiguration().openAPI(model);
            var selected = selection.config(new SwaggerConfiguration()).getOpenAPI();
            if (!"readiness".equals(selected.getPaths().get(path).getGet().getOperationId())) {
                throw new IllegalArgumentException("Missing readiness operation");
            }
            router.get("/openapi.json").handler(ctx -> ctx.response().putHeader("Content-Type", "application/json")
                    .end(io.vertx.core.buffer.Buffer.buffer(bytes)));
        } catch (Exception failure) { throw new IllegalStateException("OpenAPI fixture", failure); }
        new SwaggerUIRegistration().builder(router);
        router.post("/fixture/session").handler(ctx -> {
            String token = auth.generateToken(new JsonObject().put("sub", "fixture").put("preferred_username", "fixture reader"),
                    new JWTOptions().setAlgorithm("HS256").setExpiresInSeconds(120));
            ctx.response().addCookie(Cookie.cookie("fixtureSession", token).setHttpOnly(true).setPath("/identity"));
            ctx.response().setStatusCode(204).end();
        });
        router.get("/identity").handler(ctx -> {
            var cookie = ctx.request().getCookie("fixtureSession");
            if (cookie == null) { ctx.response().setStatusCode(401).end(); return; }
            auth.authenticate(new TokenCredentials(cookie.getValue())).onSuccess(user -> {
                var verified = new VertxJsonWebToken(user);
                String display = verified.getClaim("preferred_username");
                ctx.json(new JsonObject().put("preferred_username", display));
            }).onFailure(failure -> ctx.response().setStatusCode(401).end());
        });
        router.post("/observations").handler(BodyHandler.create(false).setBodyLimit(512)).handler(ctx -> {
            var value = ctx.body().asJsonObject();
            if (!value.fieldNames().equals(java.util.Set.of("event", "elapsedMs", "count")) ||
                    !"readiness".equals(value.getString("event")) || value.getInteger("elapsedMs") < 0 ||
                    value.getInteger("count") < 1) { ctx.response().setStatusCode(400).end(); return; }
            received.incrementAndGet();
            ctx.response().setStatusCode(204).end();
        });
        router.get("/fixture/observation-count").handler(ctx -> ctx.response().end(String.valueOf(received.get())));
    }
}
