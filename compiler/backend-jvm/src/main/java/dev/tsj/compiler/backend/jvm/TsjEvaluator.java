package dev.tsj.compiler.backend.jvm;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Embeddable TypeScript evaluator — compiles TS to JVM bytecode and executes it,
 * capturing stdout as the result.
 *
 * <p>Usage:</p>
 * <pre>{@code
 * TsjEvaluator evaluator = new TsjEvaluator();
 * TsjEvaluator.Result result = evaluator.evaluate(Path.of("graph.ts"));
 * if (result.success()) {
 *     String json = result.stdout();
 * }
 * }</pre>
 *
 * <p>The TypeScript source must write its output to stdout (e.g., via
 * {@code console.log(JSON.stringify(data))}). The evaluator captures
 * stdout and stderr separately.</p>
 */
public final class TsjEvaluator {

    private final JvmOptimizationOptions optimizationOptions;

    public TsjEvaluator() {
        this(JvmOptimizationOptions.defaults());
    }

    public TsjEvaluator(JvmOptimizationOptions optimizationOptions) {
        this.optimizationOptions = Objects.requireNonNull(optimizationOptions);
    }

    /**
     * Evaluate a TypeScript file. Compiles to JVM bytecode in a temp directory,
     * executes, and captures stdout/stderr.
     */
    public Result evaluate(Path tsFile) {
        Objects.requireNonNull(tsFile, "tsFile");
        Path tempDir = null;
        try {
            tempDir = Files.createTempDirectory("tsj-eval-");
            JvmBytecodeCompiler compiler = new JvmBytecodeCompiler();
            JvmCompiledArtifact artifact = compiler.compile(tsFile, tempDir, optimizationOptions);

            ByteArrayOutputStream stdoutBuf = new ByteArrayOutputStream();
            ByteArrayOutputStream stderrBuf = new ByteArrayOutputStream();
            try (PrintStream stdout = new PrintStream(stdoutBuf, true, StandardCharsets.UTF_8);
                 PrintStream stderr = new PrintStream(stderrBuf, true, StandardCharsets.UTF_8)) {
                new JvmBytecodeRunner().run(artifact, stdout, stderr);
            }

            return new Result(
                    stdoutBuf.toString(StandardCharsets.UTF_8).trim(),
                    stderrBuf.toString(StandardCharsets.UTF_8).trim(),
                    null);
        } catch (JvmCompilationException e) {
            return new Result(null, e.getMessage(), e);
        } catch (IOException e) {
            return new Result(null, "Failed to create temp directory: " + e.getMessage(), e);
        } finally {
            if (tempDir != null) {
                deleteRecursively(tempDir);
            }
        }
    }

    /**
     * Evaluate TypeScript source provided as a string.
     */
    public Result evaluate(String tsSource) {
        Objects.requireNonNull(tsSource, "tsSource");
        Path tmpFile = null;
        try {
            tmpFile = Files.createTempFile("tsj-eval-", ".ts");
            Files.writeString(tmpFile, tsSource);
            return evaluate(tmpFile);
        } catch (IOException e) {
            return new Result(null, "Failed to write temp file: " + e.getMessage(), e);
        } finally {
            if (tmpFile != null) {
                try { Files.deleteIfExists(tmpFile); } catch (IOException ignored) {}
            }
        }
    }

    /**
     * Result of a TypeScript evaluation.
     *
     * @param stdout captured standard output (null on failure)
     * @param stderr captured standard error or error message
     * @param error  the exception if compilation or execution failed (null on success)
     */
    public record Result(String stdout, String stderr, Exception error) {
        public boolean success() {
            return error == null;
        }
    }

    private static void deleteRecursively(Path dir) {
        try (var stream = Files.walk(dir)) {
            stream.sorted(java.util.Comparator.reverseOrder())
                    .forEach(p -> { try { Files.deleteIfExists(p); } catch (IOException ignored) {} });
        } catch (IOException ignored) {}
    }
}
