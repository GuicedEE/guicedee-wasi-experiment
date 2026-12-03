package com.guicedee.wasi.browser;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.guicedee.client.services.IJsonCodec;
import com.guicedee.modules.services.jsonrepresentation.JsonRenderException;
import com.guicedee.modules.services.jsonrepresentation.json.StringToBoolean;
import java.io.IOException;
import java.io.StringReader;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

/** Closed DTO profile using explicit Java types and the representation library's boolean converter. */
final class PageJsonCodec implements IJsonCodec {
    record Item(String name, boolean enabled) {}

    private static final ParameterizedType ITEMS = new ParameterizedType() {
        public Type getRawType() { return List.class; }
        public Type getOwnerType() { return null; }
        public Type[] getActualTypeArguments() { return new Type[]{Item.class}; }
    };

    private static boolean supportsList(Type type) {
        return type instanceof ParameterizedType list && list.getRawType() == List.class
                && java.util.Arrays.equals(list.getActualTypeArguments(), new Type[]{Item.class});
    }

    private static Item item(JsonElement node) {
        if (!node.isJsonObject()) throw new JsonRenderException("Expected DTO");
        var object = node.getAsJsonObject();
        var name = object.get("name");
        var enabled = object.get("enabled");
        if (name == null || !name.isJsonPrimitive() || !name.getAsJsonPrimitive().isString()
                || enabled == null || !enabled.isJsonPrimitive()) throw new JsonRenderException("Incomplete DTO");
        var value = new StringToBoolean().convert(enabled.getAsString());
        if (value == null) throw new JsonRenderException("Invalid boolean");
        return new Item(name.getAsString(), value);
    }

    private static JsonObject encode(Item item) {
        var object = new JsonObject();
        object.addProperty("name", item.name());
        object.addProperty("enabled", item.enabled());
        return object;
    }

    @Override public String write(Object input) {
        if (input instanceof Item item) return encode(item).toString();
        if (input instanceof List<?> list) {
            var array = new JsonArray();
            for (var member : list) {
                if (!(member instanceof Item item)) throw new JsonRenderException("Unsupported list member");
                array.add(encode(item));
            }
            return array.toString();
        }
        throw new JsonRenderException("Unsupported type");
    }

    @SuppressWarnings("unchecked")
    @Override public <T> T read(String json, Type type) {
        try (var reader = new JsonReader(new StringReader(json))) {
            reader.setStrictness(Strictness.STRICT);
            var node = JsonParser.parseReader(reader);
            if (reader.peek() != JsonToken.END_DOCUMENT) throw new JsonRenderException("Trailing input");
            if (type == Item.class) return (T) item(node);
            if (!supportsList(type) || !node.isJsonArray()) throw new JsonRenderException("Expected DTO list");
            var items = new ArrayList<Item>();
            for (var member : node.getAsJsonArray()) items.add(item(member));
            return (T) items;
        } catch (IOException | com.google.gson.JsonParseException failure) {
            throw new JsonRenderException("Invalid JSON", failure);
        }
    }

    @Override public <T> T convert(Object input, Type type) { return read(write(input), type); }
    @Override public void update(Object target, Object source) { throw new UnsupportedOperationException("Immutable DTO"); }

    static String roundTrip(String json, boolean list) {
        IJsonCodec codec = new PageJsonCodec();
        Type type = list ? ITEMS : Item.class;
        try { return codec.write(codec.copy(codec.read(json, type), type)); }
        catch (JsonRenderException invalid) { return "invalid JSON"; }
    }
}
