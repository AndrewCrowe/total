package total.compiler.check;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import total.compiler.check.Symbols.FileSymbol;
import total.compiler.check.Symbols.TypeSymbol;

/** Every file, type and function in a source set, as built by the Resolve phase. */
public final class Program {
    public final List<FileSymbol> files = new ArrayList<>();
    /** Package name to simple name to a {@link TypeSymbol} or a class-generating {@link FileSymbol}. */
    final Map<String, Map<String, Object>> packages = new LinkedHashMap<>();

    /** The Total type or file visible as {@code simpleName} in {@code file}, or null. */
    public Object lookup(FileSymbol file, String simpleName) {
        Object imported = file.imports.get(simpleName);
        if (imported != null) {
            return imported;
        }
        Map<String, Object> pkg = packages.get(file.packageName());
        return pkg == null ? null : pkg.get(simpleName);
    }

    /** The Total type visible as {@code simpleName} in {@code file}, or null. */
    public TypeSymbol lookupType(FileSymbol file, String simpleName) {
        return lookup(file, simpleName) instanceof TypeSymbol t ? t : null;
    }

    /** The Total file visible as {@code simpleName} in {@code file}, or null. */
    public FileSymbol lookupFile(FileSymbol file, String simpleName) {
        return lookup(file, simpleName) instanceof FileSymbol f ? f : null;
    }

    Object lookupQualified(String qualifiedName) {
        int dot = qualifiedName.lastIndexOf('.');
        if (dot < 0) {
            return null;
        }
        Map<String, Object> pkg = packages.get(qualifiedName.substring(0, dot));
        return pkg == null ? null : pkg.get(qualifiedName.substring(dot + 1));
    }
}
