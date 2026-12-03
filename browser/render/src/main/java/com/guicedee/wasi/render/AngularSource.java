package com.guicedee.wasi.render;

import com.jwebmp.core.base.angular.client.annotations.angular.NgComponent;
import com.jwebmp.core.base.angular.client.annotations.references.NgImportReference;
import com.jwebmp.core.base.angular.client.annotations.structures.NgField;
import com.jwebmp.core.base.angular.client.annotations.structures.NgMethod;
import com.jwebmp.core.base.angular.client.services.ComponentConfiguration;
import java.nio.file.Files;
import java.nio.file.Path;

@NgComponent(value = "guiced-fixture", standalone = true)
@NgImportReference(value = "Component", reference = "@angular/core")
@NgField("value = 1")
@NgMethod("activate() { this.value = window.guicedTwice(this.value); }")
public final class AngularSource {
    private static String generate() {
        var type = AngularSource.class;
        var component = type.getAnnotation(NgComponent.class);
        var config = new ComponentConfiguration<>();
        config.getImportReferences().add(type.getAnnotation(NgImportReference.class));
        config.getFields().add(type.getAnnotation(NgField.class));
        config.getMethods().add(type.getAnnotation(NgMethod.class));
        return config.renderImportStatements() + "\n@Component({selector: '" + component.value()
                + "', standalone: " + component.standalone()
                + ", template: '<button (click)=\"activate()\">Double</button><output>{{ value }}</output>'})\n"
                + "export class FixtureComponent {\n" + config.renderFields() + config.renderMethods() + "}\n";
    }

    public static void main(String[] args) throws Exception {
        String source = generate();
        if (!source.equals(generate())) throw new IllegalStateException("Component generation changed across runs");
        Path target = Path.of(args[0]);
        Files.createDirectories(target.getParent());
        Files.writeString(target, source);
    }
}
