package dev.tsj.compiler.backend.jvm;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TsjEvaluatorTest {

    private final TsjEvaluator evaluator = new TsjEvaluator();

    @Test
    void evaluateSimpleConsoleLog(@TempDir Path tempDir) throws IOException {
        Path tsFile = tempDir.resolve("hello.ts");
        Files.writeString(tsFile, "console.log(\"hello world\");");

        TsjEvaluator.Result result = evaluator.evaluate(tsFile);

        assertTrue(result.success(), "Expected success but got: " + result.stderr());
        assertEquals("hello world", result.stdout());
    }

    @Test
    void evaluateJsonOutput(@TempDir Path tempDir) throws IOException {
        Path tsFile = tempDir.resolve("json.ts");
        Files.writeString(tsFile, """
                const data = { kind: "single", namespace: "test", name: "simple" };
                console.log(JSON.stringify(data));
                """);

        TsjEvaluator.Result result = evaluator.evaluate(tsFile);

        assertTrue(result.success(), "Expected success but got: " + result.stderr());
        assertTrue(result.stdout().contains("\"kind\":\"single\""));
        assertTrue(result.stdout().contains("\"namespace\":\"test\""));
    }

    @Test
    void evaluateFromString() {
        TsjEvaluator.Result result = evaluator.evaluate(
                "console.log(\"from-string\");");

        assertTrue(result.success(), "Expected success but got: " + result.stderr());
        assertEquals("from-string", result.stdout());
    }

    @Test
    void evaluateSyntaxErrorReturnsFailure(@TempDir Path tempDir) throws IOException {
        Path tsFile = tempDir.resolve("bad.ts");
        Files.writeString(tsFile, "const x: = ;");

        TsjEvaluator.Result result = evaluator.evaluate(tsFile);

        assertFalse(result.success());
        assertNotNull(result.error());
    }

    @Test
    void evaluateRuntimeErrorReturnsFailure(@TempDir Path tempDir) throws IOException {
        Path tsFile = tempDir.resolve("error.ts");
        Files.writeString(tsFile, "throw new Error(\"boom\");");

        TsjEvaluator.Result result = evaluator.evaluate(tsFile);

        assertFalse(result.success());
        assertNotNull(result.error());
    }
}
