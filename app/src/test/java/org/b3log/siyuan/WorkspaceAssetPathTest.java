package org.b3log.siyuan;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assume.assumeNoException;

public final class WorkspaceAssetPathTest {
    private static final String NOTEBOOK = "20261001123000-abcdefg";

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void resolvesGlobalAndNotebookAssets() throws IOException {
        final File workspace = folder.newFolder("workspace");
        final File global = createFile(workspace, "data/assets/scan + notes #1.png");
        assertEquals(global, WorkspaceAssetPath.findFile(workspace, "assets/scan%20+%20notes%20%231.png?size=2#preview",
                decoded -> {
                    assertEquals("assets/scan + notes #1.png", decoded);
                    return decoded;
                }));

        final File notebook = createFile(workspace, "data/" + NOTEBOOK + "/doc/assets/scan.png");
        assertEquals(notebook, WorkspaceAssetPath.findFile(workspace, "assets/scan.png", decoded -> notebook.getPath()));
        assertNull(WorkspaceAssetPath.findFile(workspace, "assets/missing.png", decoded -> decoded));
    }

    @Test
    public void rejectsInvalidReferencesBeforeLookup() throws IOException {
        final File workspace = folder.newFolder("workspace");
        for (final String reference : new String[]{"assets/", "assets//scan.png", "assets/./scan.png",
                "assets/nested/../scan.png", "assets/nested/%2e%2e/scan.png", "assets/folder%5Cscan.png"}) {
            assertThrows(reference, IOException.class, () -> WorkspaceAssetPath.findFile(workspace, reference,
                    decoded -> { throw new AssertionError("invalid reference reached lookup"); }));
        }
    }

    @Test
    public void rejectsLookupResultsOutsideAssetDirectories() throws IOException {
        final File workspace = folder.newFolder("workspace");
        final File another = folder.newFolder("workspace-other");
        final File outside = createFile(another, "data/assets/scan.png");
        final File nonAsset = createFile(workspace, "data/other/assets/scan.png");
        final File different = createFile(workspace, "data/assets/different.png");
        for (final File unexpected : new File[]{outside, nonAsset, different}) {
            assertThrows(IOException.class, () -> WorkspaceAssetPath.findFile(workspace, "assets/scan.png",
                    decoded -> unexpected.getPath()));
        }
    }

    @Test
    public void rejectsAssetSymlinksThatLeaveTheirDirectory() throws IOException {
        final File workspace = folder.newFolder("workspace");
        final File outside = createFile(workspace, "data/unrelated.png");
        final Path link = Files.createDirectories(workspace.toPath().resolve("data/assets")).resolve("scan.png");
        try {
            Files.createSymbolicLink(link, outside.toPath());
        } catch (final IOException | UnsupportedOperationException e) {
            assumeNoException(e);
        }
        assertThrows(IOException.class, () -> WorkspaceAssetPath.findFile(workspace, "assets/scan.png",
                decoded -> link.toString()));
    }

    private static File createFile(final File workspace, final String relativePath) throws IOException {
        final Path path = workspace.toPath().resolve(relativePath);
        Files.createDirectories(path.getParent());
        return Files.createFile(path).toRealPath().toFile();
    }
}
