import com.teoria_computacao.av3.CodeGenerator;
import com.teoria_computacao.av3.Compiler;
import com.teoria_computacao.av3.SemanticAnalyzer;
import org.antlr.v4.runtime.tree.ParseTree;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Compila programas AV3, executa o Java gerado e confere o que ele imprime. */
public class CompilerTest {

    @TempDir
    Path dir;

    private String run(String code, String input) throws Exception {
        ParseTree tree = Compiler.parse(code);
        assertNotNull(tree, "erro de sintaxe");
        SemanticAnalyzer analyzer = new SemanticAnalyzer();
        analyzer.visit(tree);
        assertFalse(analyzer.hasErrors(), () -> analyzer.getErrors().toString());
        CodeGenerator generator = new CodeGenerator(analyzer.getSymbolTable());
        generator.visit(tree);

        Path source = Files.writeString(dir.resolve("ProgramaGerado.java"), generator.getGeneratedCode());
        Path in = Files.writeString(dir.resolve("in.txt"), input);
        Path out = dir.resolve("out.txt");
        Process process = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(), source.toString())
                .redirectErrorStream(true).redirectInput(in.toFile()).redirectOutput(out.toFile()).start();
        if (!process.waitFor(30, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            fail("o programa gerado não terminou");
        }
        return Files.readString(out).strip().replace("\r\n", "\n");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "printf(1 + 2 + 3);                                       | 6",
            "printf(2 * 3 * 4 - 10 / 5 - 1);                          | 21",
            "int a = 5; printf(- -a);                                 | 5",
            "printf(010);                                             | 10",
            "int n = 5; printf(\"v: \", n + 1);                       | v: 6",
            "int a = 1; int b = 2; printf(a, b);                      | 12",
            "int x = 1; x = 2; int y = x; printf(y);                  | 2",
            "int x = 1; if (x == 1) { int y = 5; printf(y); }         | 5",
            "int x = 1; { int x = 2; printf(x); } printf(\"\", x);    | `2\n1`",
            "int x; printf(x);                                        | 0",
            "int class = 3; int scanner = 4; printf(class + scanner); | 7",
            "int f = 1; for (int i = 1; i <= 5; i = i + 1) { f = f * i; } printf(f); | 120"
    })
    public void executa(String code, String expected) throws Exception {
        assertEquals(expected, run(code, ""));
    }

    @Test
    public void scanf_leCadaTipoEmUmaLinha() throws Exception {
        String code = "int n; double d; bool b; scanf(n); scanf(d); scanf(b); printf(n, \" \", d, \" \", b);";
        assertEquals("7 3.5 true", run(code, "7\n3.5\ntrue\n"));
    }

    @Test
    public void scanf_semChavesSoLeQuandoACondicaoVale() throws Exception {
        String code = "int a = 1; int b; if (a == 2) scanf(a); scanf(b); printf(a, \" \", b);";
        assertEquals("1 9", run(code, "9\n"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"int x = 10 @;", "int x", "{ int x;", "if x x = 1;"})
    public void recusaErrosLexicosESintaticos(String code) {
        assertNull(Compiler.parse(code));
    }
}
