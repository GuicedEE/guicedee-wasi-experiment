package com.guicedee.wasi.browser;

import java.util.Collection;
import org.teavm.extension.spi.reflection.SimpleReflectionPolicy;
import org.teavm.extension.spi.resources.ResourcesPolicy;

/** Build-time registration consumed by TeaVM's compiler. */
public final class BrowserMetadataPolicy extends SimpleReflectionPolicy implements ResourcesPolicy {
    @Override
    protected void setup() {
        System.out.println("Registering browser metadata");
        selectClass("com.guicedee.wasi.browser.PageBean$Bean")
                .reflectableMethods(namedEither("<init>", "start", "stop"));
        selectClass("com.guicedee.wasi.browser.PageConfiguration").reflectableFields(named("attempts"));
        selectClass("com.guicedee.wasi.browser.MetadataFixture$Endpoint")
                .foundByName().reflectableMethods(named("answer"));
    }

    @Override
    public String[] supplyResources(Collection<? extends String> classes) {
        return new String[]{"browser-fixture.txt"};
    }
}
