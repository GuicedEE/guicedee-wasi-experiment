package com.guicedee.wasi.server;

import com.guicedee.modules.services.excelrepresentation.ExcelReader;
import com.guicedee.rest.pathing.HttpMethodHandler;
import com.guicedee.vertx.web.spi.VertxRouterConfigurator;
import io.vertx.core.Vertx;
import io.vertx.core.buffer.Buffer;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import io.vertx.ext.web.handler.BodyHandler;
import com.guicedee.wasi.contracts.ItemResource;
import com.guicedee.wasi.contracts.Item;
import jakarta.ws.rs.Path;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/** Loopback-only JVM routes for the browser client and server boundary tests. */
public final class FixtureServer implements VertxRouterConfigurator<FixtureServer>, ItemResource {
    private final java.nio.file.Path browser;
    private final Vertx vertx;
    private final java.nio.file.Path fixture;
    private final java.nio.file.Path bundle;

    private FixtureServer(Vertx vertx, java.nio.file.Path browser) {
        this.browser = browser;
        this.vertx = vertx;
        fixture = browser.resolve("fixture");
        bundle = browser.resolve("target/bundle");
    }

    @Override public Router builder(Router router) {
        router.get("/").handler(ctx -> send(ctx, fixture.resolve("index.html"), "text/html"));
        for (String file : new String[]{"host.js", "worker.js", "serial.js"}) {
            router.get("/" + file).handler(ctx -> send(ctx, fixture.resolve(file), "application/javascript"));
        }
        router.get("/fixture.wasm").handler(ctx -> send(ctx, bundle.resolve("fixture.wasm"), "application/wasm"));
        router.get("/fixture.wasm-runtime.js").handler(ctx -> send(ctx, bundle.resolve("fixture.wasm-runtime.js"), "application/javascript"));
        router.get("/sample.xlsx").blockingHandler(this::sample);
        router.post("/workbook").handler(BodyHandler.create(false).setBodyLimit(65536)).blockingHandler(this::workbook);
        try {
            var resource = ItemResource.class.getDeclaredMethod("echo", Item.class);
            router.route(HttpMethodHandler.getHttpMethod(resource), ItemResource.class.getAnnotation(Path.class).value())
                    .handler(BodyHandler.create(false).setBodyLimit(4096)).handler(this::echo);
        } catch (NoSuchMethodException e) { throw new IllegalStateException(e); }
        router.get("/invalid-json").handler(ctx -> ctx.response().end("{"));
        router.get("/slow-item").handler(ctx -> { /* caller cancels the outstanding request */ });
        router.get("/readiness.js").handler(ctx -> send(ctx, bundle.resolve("readiness.js"), "application/javascript"));
        var angularFiles = browser.resolve("render/target/angular/browser");
        router.get("/angular/*").handler(io.vertx.ext.web.handler.StaticHandler.create(
                io.vertx.ext.web.handler.FileSystemAccess.ROOT, angularFiles.toString()).setCachingEnabled(false));
        router.get("/bootstrap.css").handler(ctx -> send(ctx, browser.resolve("render/node_modules/bootstrap/dist/css/bootstrap.min.css"), "text/css"));
        router.get("/bootstrap.js").handler(ctx -> send(ctx, browser.resolve("render/node_modules/bootstrap/dist/js/bootstrap.bundle.min.js"), "application/javascript"));
        new ServiceRoutes().register(router, vertx);
        DiscoveryRoutes.register(vertx, router);
        return router;
    }

    private static void send(RoutingContext ctx, java.nio.file.Path file, String mime) {
        ctx.response().putHeader("Content-Type", mime).sendFile(file.toString());
    }

    @Override public Item echo(Item item) { return item; }

    private void echo(RoutingContext ctx) {
        if (!"application/json".equals(ctx.request().getHeader("Content-Type"))) { ctx.fail(415); return; }
        if (!"snapshot-client".equals(ctx.request().getHeader("X-Fixture"))) { ctx.fail(400); return; }
        try {
            var dto = ctx.body().asJsonObject();
            Item incoming = new Item(dto.getString("name"), dto.getBoolean("enabled"));
            Item echoed = echo(incoming);
            ctx.response().putHeader("Content-Type", "application/json").end(
                    new io.vertx.core.json.JsonObject().put("name", echoed.name()).put("enabled", echoed.enabled()).encode());
        } catch (RuntimeException invalid) { ctx.fail(400); }
    }

    private void sample(RoutingContext ctx) {
        try (var workbook = new XSSFWorkbook(); var out = new ByteArrayOutputStream()) {
            var row = workbook.createSheet("demo").createRow(0);
            row.createCell(0).setCellValue("Guiced");
            row.createCell(1).setCellValue(27);
            workbook.write(out);
            ctx.response().putHeader("Content-Type", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                    .end(Buffer.buffer(out.toByteArray()));
        } catch (Exception e) { ctx.fail(e); }
    }

    private void workbook(RoutingContext ctx) {
        try (var reader = new ExcelReader(new ByteArrayInputStream(ctx.body().buffer().getBytes()), "xlsx")) {
            ctx.response().end(reader.getCell(0, 0).getStringCellValue() + "/" + (int) reader.getCell(0, 1).getNumericCellValue());
        } catch (Exception invalid) { ctx.response().setStatusCode(422).end("Invalid workbook"); }
    }

    public static void main(String[] args) throws Exception {
        var vertx = Vertx.vertx();
        try {
            var service = new FixtureServer(vertx, java.nio.file.Path.of(args[0]).toAbsolutePath());
            var router = service.builder(Router.router(vertx));
            var server = vertx.createHttpServer().requestHandler(router).listen(0, "127.0.0.1").await();
            System.out.println("FIXTURE_ORIGIN=http://127.0.0.1:" + server.actualPort());
            System.out.flush();
            System.in.read();
        } finally { vertx.close().await(); }
    }
}
