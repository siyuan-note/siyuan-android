package org.b3log.siyuan;

import java.io.File;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.function.Function;
import java.util.regex.Pattern;

final class WorkspaceAssetPath {
    private static final Pattern NOTEBOOK_ID = Pattern.compile("[0-9]{14}-[a-z0-9]{7}");

    private WorkspaceAssetPath() {
    }

    static File findFile(final File workspace, final String reference, final Function<String, String> lookup)
            throws IOException {
        if (!workspace.isAbsolute()) {
            throw new IOException("workspace path is unavailable");
        }
        final String decoded = decodeReference(reference);
        final Path suffix = new File(decoded).toPath();
        // 内核会把问号及后续内容当作查询参数。文件名含问号时沿用全局资源目录回退。
        final String resolved = decoded.contains("?") ? "" : lookup.apply(decoded);
        final Path data = workspace.toPath().normalize().resolve("data");
        final File found = new File(resolved);
        final Path candidate = found.isAbsolute() ? found.toPath().normalize() : data.resolve(suffix);
        if (!candidate.startsWith(data) || !candidate.endsWith(suffix)) {
            throw new IOException("resolved file is outside workspace assets");
        }

        final Path relative = data.relativize(candidate);
        final Path assetRoot = relative.subpath(0, relative.getNameCount() - suffix.getNameCount() + 1);
        if (assetRoot.getNameCount() > 1 && !NOTEBOOK_ID.matcher(assetRoot.getName(0).toString()).matches()) {
            throw new IOException("resolved file is outside notebook assets");
        }

        final Path realFile;
        try {
            realFile = candidate.toRealPath();
        } catch (final NoSuchFileException ignored) {
            return null;
        }
        final Path realAssetRoot = workspace.toPath().toRealPath().resolve("data").resolve(assetRoot);
        if (!realFile.startsWith(realAssetRoot) || realFile.equals(realAssetRoot) || !Files.isRegularFile(realFile)) {
            throw new IOException("resolved file is outside the asset directory or is not a regular file");
        }
        return realFile.toFile();
    }

    private static String decodeReference(final String reference) throws IOException {
        final String path = reference.split("[?#]", 2)[0];
        final String decoded = URLDecoder.decode(path.replace("+", "%2B"), "UTF-8");
        if (!decoded.startsWith("assets/") || decoded.indexOf('\\') >= 0 || decoded.indexOf('\0') >= 0) {
            throw new IOException("invalid asset reference");
        }
        for (final String part : decoded.split("/", -1)) {
            if (part.isEmpty() || ".".equals(part) || "..".equals(part)) {
                throw new IOException("invalid asset path component");
            }
        }
        return decoded;
    }
}
