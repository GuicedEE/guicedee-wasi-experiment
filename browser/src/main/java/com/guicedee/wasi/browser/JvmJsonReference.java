package com.guicedee.wasi.browser;

import com.guicedee.wasi.contracts.Item;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/** Produce the independent JVM wire strings used by both browser runs. */
public final class JvmJsonReference {
    public static void main(String[] args) throws Exception {
        var mapper = JsonMapper.builder().build();
        var first = new Item("tea \"leaf\" Ω", true);
        var second = new Item("line\nbreak", false);
        var single = mapper.writeValueAsString(first);
        var list = mapper.writeValueAsString(List.of(first, second));
        Files.writeString(Path.of(args[0]), mapper.writeValueAsString(Map.of("single", single, "list", list)));
    }
}
