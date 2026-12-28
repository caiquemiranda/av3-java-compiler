package com.teoria_computacao.av3;

import com.teoria_computacao.av3.parser.Av3BaseVisitor;
import com.teoria_computacao.av3.parser.Av3Parser;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.tree.ParseTree;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.lang.model.SourceVersion;

/**
 * Code Generator - Updated to re-populate Symbol Table locally
 * to ensure variable types are available during generation.
 */
public class CodeGenerator extends Av3BaseVisitor<String> {

    private final SymbolTable symbolTable;
    private StringBuilder mainBody;
    // AV3 name -> Java name, one map per open scope
    private final Deque<Map<String, String>> javaNames = new ArrayDeque<>();
    private StringBuilder setup;

    public CodeGenerator(SymbolTable symbolTable) {
        // We use the symbol table passed in, but we might need to re-declare vars
        // if the previous analysis cleared the scopes.
        this.symbolTable = symbolTable;

        this.mainBody = new StringBuilder();
        this.javaNames.push(new HashMap<>());
        this.setup = new StringBuilder();

        this.setup.append("\t\t// Setup for keyboard input (scanf)\n");
        this.setup.append("\t\tjava.util.Scanner scanner = new java.util.Scanner(System.in);\n\n");
    }

    public String getGeneratedCode() {
        return "public class ProgramaGerado {\n" +
                "\tpublic static void main(String[] args) {\n\n" +
                setup.toString() +
                mainBody.toString() + "\n" +
                "\t\t// Close the scanner at the end\n" +
                "\t\tscanner.close();\n" +
                "\t}\n" +
                "}\n";
    }

    @Override
    public String visitProg(Av3Parser.ProgContext ctx) {
        // Source order matters: a declaration may read a variable assigned before it
        mainBody.append(indent(translateChildren(ctx), "\t\t"));
        return null;
    }

    private String translateChildren(ParserRuleContext ctx) {
        StringBuilder code = new StringBuilder();
        for (ParseTree child : ctx.children) {
            if (child instanceof Av3Parser.DeclarationContext || child instanceof Av3Parser.StatementContext) {
                code.append(visit(child)).append("\n");
            }
        }
        return code.toString();
    }

    private static String indent(String code, String prefix) {
        return code.replaceAll("(?m)^(?=.)", prefix);
    }

    // --- register variables in SymbolTable ---

    @Override
    public String visitVarDecl(Av3Parser.VarDeclContext ctx) {
        return declare(ctx.type(), ctx.ID().getText(), null) + ";";
    }

    @Override
    public String visitVarInitDecl(Av3Parser.VarInitDeclContext ctx) {
        return declare(ctx.type(), ctx.ID().getText(), visit(ctx.expression())) + ";";
    }

    /** Registers the variable and returns its Java declaration, without the semicolon. */
    private String declare(Av3Parser.TypeContext typeCtx, String id, String value) {
        String typeStr = translateType(typeCtx);
        symbolTable.declare(new Symbol(id, getTypeFromStr(typeStr), 0, 0));

        // Java forbids reserved words and shadowing a local variable, but AV3 allows both
        String javaName = id;
        for (int i = 2; isTaken(javaName); i++) {
            javaName = id + "_" + i;
        }
        javaNames.peek().put(id, javaName);

        // Java rejects reading a variable that was never assigned
        if (value == null) {
            value = typeStr.equals("boolean") ? "false" : typeStr.equals("double") ? "0.0" : "0";
        }
        return typeStr + " " + javaName + " = " + value;
    }

    private boolean isTaken(String name) {
        return SourceVersion.isKeyword(name) || name.equals("scanner") || name.equals("args")
                || javaNames.stream().anyMatch(scope -> scope.containsValue(name));
    }

    private String javaName(String id) {
        for (Map<String, String> scope : javaNames) {
            if (scope.containsKey(id)) return scope.get(id);
        }
        return id;
    }

    private void enterScope() {
        symbolTable.enterScope();
        javaNames.push(new HashMap<>());
    }

    private void exitScope() {
        symbolTable.exitScope();
        javaNames.pop();
    }
    // Helper to convert Java type string back to Enum Type
    private Type getTypeFromStr(String typeStr) {
        if (typeStr.equals("int")) return Type.INT;
        if (typeStr.equals("double")) return Type.DOUBLE;
        if (typeStr.equals("boolean")) return Type.BOOL;
        return Type.VOID;
    }

    // --- STATEMENTS ---

    @Override
    public String visitStmtAssign(Av3Parser.StmtAssignContext ctx) {
        String assignStr = visit(ctx.assignment());
        return assignStr + ";";
    }

    @Override
    public String visitStmtIfElse(Av3Parser.StmtIfElseContext ctx) {
        String cond = visit(ctx.expression());
        String thenStmt = visit(ctx.statement(0));
        String elseStmt = "";
        if (ctx.statement(1) != null) {
            elseStmt = " else " + visit(ctx.statement(1));
        }
        return "if (" + cond + ") " + thenStmt + elseStmt;
    }

    @Override
    public String visitStmtWhile(Av3Parser.StmtWhileContext ctx) {
        String cond = visit(ctx.expression());
        String body = visit(ctx.statement());
        return "while (" + cond + ") " + body;
    }

    @Override
    public String visitStmtDoWhile(Av3Parser.StmtDoWhileContext ctx) {
        String body = visit(ctx.statement());
        String cond = visit(ctx.expression());
        return "do " + body + " while (" + cond + ");";
    }

    @Override
    public String visitStmtFor(Av3Parser.StmtForContext ctx) {
        enterScope();
        String init = visit(ctx.forInit());
        String cond = visit(ctx.expression());
        String update = visit(ctx.forUpdate());
        String body = visit(ctx.statement());
        exitScope();
        return "for (" + init + "; " + cond + "; " + update + ") " + body;
    }

    @Override
    public String visitStmtPrintf(Av3Parser.StmtPrintfContext ctx) {
        String args = visit(ctx.printfArgs());
        return "System.out.println(" + args + ");";
    }

    @Override
    public String visitStmtScanf(Av3Parser.StmtScanfContext ctx) {
        String varName = ctx.ID().getText();
        Symbol symbol = symbolTable.lookup(varName);
        if (symbol == null) {
            throw new IllegalStateException("Symbol '" + varName + "' not found");
        }

        // Reads the whole line, so a leftover newline never affects the next scanf
        String line = "scanner.nextLine().trim()";
        String value = switch (symbol.getType()) {
            case INT -> "Integer.parseInt(" + line + ")";
            case DOUBLE -> "Double.parseDouble(" + line + ")";
            case BOOL -> "Boolean.parseBoolean(" + line + ")";
            default -> throw new IllegalStateException("Cannot scanf type " + symbol.getType());
        };
        return javaName(varName) + " = " + value + ";";
    }

    @Override
    public String visitStmtBlock(Av3Parser.StmtBlockContext ctx) {
        return visit(ctx.block());
    }

    @Override
    public String visitBlock(Av3Parser.BlockContext ctx) {
        enterScope();
        String body = indent(translateChildren(ctx), "\t");
        exitScope();
        return "{\n" + body + "}";
    }

    // --- FOR-LOOP PARTS ---

    @Override
    public String visitForVarDecl(Av3Parser.ForVarDeclContext ctx) {
        return declare(ctx.type(), ctx.ID().getText(), null);
    }

    @Override
    public String visitForInitDecl(Av3Parser.ForInitDeclContext ctx) {
        return declare(ctx.type(), ctx.ID().getText(), visit(ctx.expression()));
    }

    // --- EXPRESSIONS ---

    @Override
    public String visitAssignment(Av3Parser.AssignmentContext ctx) {
        return javaName(ctx.ID().getText()) + " = " + visit(ctx.expression());
    }

    @Override
    public String visitPrintfArgs(Av3Parser.PrintfArgsContext ctx) {
        List<String> args = new ArrayList<>();
        if (ctx.STRING_LIT() != null) {
            args.add(ctx.STRING_LIT().getText());
        }
        for (Av3Parser.ExpressionContext exprCtx : ctx.expression()) {
            args.add(visit(exprCtx));
        }
        if (args.size() == 1) return args.get(0);

        // Each argument is printed on its own: "n: " + (a + b), never "n: " + a + b
        for (int i = 0; i < args.size(); i++) {
            String arg = args.get(i);
            if (!arg.startsWith("\"") && !arg.matches("[\\w.]+")) {
                args.set(i, "(" + arg + ")");
            }
        }
        if (!args.get(0).startsWith("\"")) args.add(0, "\"\"");
        return String.join(" + ", args);
    }

    // --- PRECEDENCE ---

    /** Joins every operand and operator of a chain such as a + b - c. */
    private String joinOperands(ParserRuleContext ctx) {
        List<String> parts = new ArrayList<>();
        for (ParseTree child : ctx.children) {
            parts.add(child instanceof ParserRuleContext ? visit(child) : child.getText());
        }
        return String.join(" ", parts);
    }

    @Override
    public String visitOrExpression(Av3Parser.OrExpressionContext ctx) {
        return joinOperands(ctx);
    }

    @Override
    public String visitAndExpression(Av3Parser.AndExpressionContext ctx) {
        return joinOperands(ctx);
    }

    @Override
    public String visitEqExpression(Av3Parser.EqExpressionContext ctx) {
        return joinOperands(ctx);
    }

    @Override
    public String visitRelExpression(Av3Parser.RelExpressionContext ctx) {
        return joinOperands(ctx);
    }

    @Override
    public String visitAddExpression(Av3Parser.AddExpressionContext ctx) {
        return joinOperands(ctx);
    }

    @Override
    public String visitMulExpression(Av3Parser.MulExpressionContext ctx) {
        return joinOperands(ctx);
    }

    @Override
    public String visitUnaryExpression(Av3Parser.UnaryExpressionContext ctx) {
        if (ctx.primary() != null) return visit(ctx.primary());
        String op = ctx.getChild(0).getText();
        String expr = visit(ctx.unaryExpression());
        // -(-x), because --x would be a decrement in Java
        return expr.startsWith(op) ? op + "(" + expr + ")" : op + expr;
    }

    @Override
    public String visitPrimary(Av3Parser.PrimaryContext ctx) {
        if (ctx.literal() != null) return visit(ctx.literal());
        if (ctx.ID() != null) return javaName(ctx.ID().getText());
        return "(" + visit(ctx.expression()) + ")";
    }

    @Override
    public String visitLiteral(Av3Parser.LiteralContext ctx) {
        // Java would read 010 as octal
        if (ctx.INT_LIT() != null) return ctx.getText().replaceFirst("^0+(?=\\d)", "");
        return ctx.getText();
    }

    private String translateType(Av3Parser.TypeContext ctx) {
        if (ctx.INT_T() != null) return "int";
        if (ctx.DOUBLE_T() != null) return "double";
        if (ctx.BOOL_T() != null) return "boolean";
        return "void";
    }
}