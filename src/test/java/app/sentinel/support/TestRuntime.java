package app.sentinel.support;

import app.sentinel.composition.CompositionRoot;
import app.sentinel.infrastructure.AppPaths;

import java.nio.file.Files;
import java.nio.file.Path;

public final class TestRuntime implements AutoCloseable {
    public final Path directory;
    public final CompositionRoot root;

    public TestRuntime() throws Exception {
        this.directory = Files.createTempDirectory("sentinel-test");
        this.root = new CompositionRoot(new AppPaths(directory));
    }

    @Override
    public void close() {
        root.close();
    }
}
