package com.guicedee.wasi.server;

import com.guicedee.consul.resolver.ConsulEndpointResolver;
import com.guicedee.vertx.servicediscovery.ServiceResolverOptions;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.core.net.SocketAddress;
import io.vertx.core.spi.endpoint.EndpointBuilder;
import io.vertx.ext.consul.ConsulClient;
import io.vertx.ext.consul.ConsulClientOptions;
import io.vertx.ext.web.Router;
import io.vertx.serviceresolver.ServiceAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A private loopback Consul wire fixture and a browser-facing discovery projection. */
@ServiceResolverOptions(type = "consul", consulPassingOnly = true)
final class DiscoveryRoutes {
    private static final class Servers implements EndpointBuilder<List<SocketAddress>, SocketAddress> {
        final List<SocketAddress> servers = new ArrayList<>();
        public Servers addServer(SocketAddress server, String key) { servers.add(server); return this; }
        public List<SocketAddress> build() { return List.copyOf(servers); }
    }

    static void register(Vertx vertx, Router router) {
        var token = UUID.randomUUID().toString();
        var privateRouter = Router.router(vertx);
        privateRouter.get("/v1/health/service/:name").handler(ctx -> {
            if (!token.equals(ctx.request().getHeader("X-Consul-Token")) || !ctx.queryParams().contains("passing")) {
                ctx.response().setStatusCode(403).end(); return;
            }
            var entries = new JsonArray();
            if (ctx.pathParam("name").equals("inventory")) {
                entries.add(new JsonObject().put("Node", new JsonObject().put("Node", "private-fixture").put("Address", "127.0.0.1"))
                        .put("Service", new JsonObject().put("Service", "inventory").put("Address", "127.0.0.1").put("Port", 8701))
                        .put("Checks", new JsonArray()));
            }
            ctx.response().putHeader("X-Consul-Index", "1");
            ctx.json(entries);
        });
        var privateServer = vertx.createHttpServer().requestHandler(privateRouter).listen(0, "127.0.0.1").await();
        var client = ConsulClient.create(vertx, new ConsulClientOptions()
                .setHost("127.0.0.1").setPort(privateServer.actualPort()).setAclToken(token));
        var options = DiscoveryRoutes.class.getAnnotation(ServiceResolverOptions.class);
        var resolver = new ConsulEndpointResolver<List<SocketAddress>>(vertx, client, options.consulPassingOnly());
        router.get("/discovery/:name").handler(ctx -> {
            String origin = ctx.request().getHeader("Origin");
            if (origin != null && !origin.equals("http://" + ctx.request().authority())) {
                ctx.response().setStatusCode(403).end(); return;
            }
            String name = ctx.pathParam("name");
            if (!name.equals("inventory") && !name.equals("empty")) { ctx.response().setStatusCode(404).end(); return; }
            resolver.resolve(ServiceAddress.of(name), new Servers()).onSuccess(endpoints -> {
                if (endpoints.size() != 1 || endpoints.getFirst().port() != 8701) { ctx.fail(502); return; }
                ctx.json(new JsonObject().put("path", "/catalog/inventory"));
            }).onFailure(failure -> ctx.response().setStatusCode(503).end());
        });
        router.get("/catalog/:view").handler(ctx -> {
            if (!List.of("inventory", "alternate").contains(ctx.pathParam("view"))) { ctx.fail(404); return; }
            ctx.json(new JsonObject().put("name", ctx.pathParam("view")).put("enabled", true));
        });
    }
}
