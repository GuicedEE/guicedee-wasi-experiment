package com.google.inject.internal.aop;

import com.guicedee.wasi.experiment.GuiceProbe;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.reflect.Executable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Build-host entry point in Guice's package to access the pinned enhancer emitter. */
public final class PrepareServiceEnhancer {
    public static void main(String[] args) throws Exception {
        Path output = Path.of(args[0]);
        var service = GuiceProbe.Service.class;
        var constructor = service.getConstructor(GuiceProbe.Dependency.class);
        var method = service.getDeclaredMethod("value");
        var members = List.<Executable>of(constructor, method);
        var generator = new Enhancer(service, Map.of(), true);
        var classFile = ClassFile.of();
        var model = classFile.parse(generator.generateGlue(members));
        var name = model.thisClass().asInternalName();
        // The JVM initializer installs a MethodHandle for dynamic lookup. WASI calls
        // the very same generated GUICE$TRAMPOLINE statically, by member index.
        var bytes = classFile.transformClass(model, ClassTransform.dropping(element ->
                element instanceof FieldModel f && f.fieldName().equalsString("GUICE$INVOKERS")
                || element instanceof MethodModel m && m.methodName().equalsString("<clinit>")));
        Files.createDirectories(output.resolve(name).getParent());
        Files.write(output.resolve(name + ".class"), bytes);
        String source = """
                package com.guicedee.wasi.aop;
                import java.util.function.BiFunction;
                final class PreparedCalls {
                    static BiFunction<Object, Object[], Object> forSignature(String signature) {
                        int index = switch (signature) {
                            case "%s" -> 0;
                            case "%s" -> 1;
                            default -> throw new IllegalArgumentException("Unregistered Guice member: " + signature);
                        };
                        return (context, args) -> %s.GUICE$TRAMPOLINE(index, context, args);
                    }
                }
                """.formatted(ClassBuilding.signature(constructor), ClassBuilding.signature(method), name.replace('/', '.'));
        Files.writeString(Path.of(args[1]), source);
    }
}
