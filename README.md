# Compilador AV3

[![Testes](https://github.com/caiquemiranda/av3-java-compiler/actions/workflows/testes.yml/badge.svg)](https://github.com/caiquemiranda/av3-java-compiler/actions/workflows/testes.yml)

Compilador de AV3, uma linguagem pequena com sintaxe parecida com a de C. Ele lê um programa `.av3`, aponta os erros e gera um programa Java equivalente, pronto para executar.

Feito em Java 21 com [ANTLR 4](https://www.antlr.org/), como trabalho em grupo da disciplina de Teoria da Computação.

## Exemplo

**Entrada:** [`examples/factorial.av3`](examples/factorial.av3)

```c
int n;
int fatorial = 1;

printf("Digite um numero:");
scanf(n);

for (int i = 2; i <= n; i = i + 1) {
    fatorial = fatorial * i;
}

printf("Fatorial de ", n, " = ", fatorial);
```

**Trecho do Java gerado:**

```java
int n = 0;
int fatorial = 1;
System.out.println("Digite um numero:");
n = Integer.parseInt(scanner.nextLine().trim());
for (int i = 2; i <= n; i = i + 1) {
	fatorial = fatorial * i;
}
System.out.println("Fatorial de " + n + " = " + fatorial);
```

**Execução, com a entrada `5`:**

```
Digite um numero:
Fatorial de 5 = 120
```

## Como usar

Você precisa do Java 21 ou mais novo. Os comandos são os mesmos no Windows, no Linux e no macOS.

1. Baixe o `av3-java-compiler-1.0.0.jar` na [página da versão mais recente](https://github.com/caiquemiranda/av3-java-compiler/releases/latest).

2. Na mesma pasta, salve o [`factorial.av3`](examples/factorial.av3) e compile:

   ```
   java -jar av3-java-compiler-1.0.0.jar factorial.av3
   ```

3. Execute o Java gerado:

   ```
   java ProgramaGerado1.java
   ```

O arquivo é criado na pasta atual. A cada compilação, o número aumenta: `ProgramaGerado2.java`, `ProgramaGerado3.java` e assim por diante.

## Como funciona

| Etapa | O que faz | Onde está |
| --- | --- | --- |
| Análise léxica e sintática | Divide o código em tokens e monta a árvore sintática | [`Av3.g4`](grammar/Av3.g4), com o ANTLR |
| Análise semântica | Confere tipos, escopos e declarações | [`SemanticAnalyzer.java`](src/main/java/com/teoria_computacao/av3/SemanticAnalyzer.java) |
| Geração de código | Percorre a árvore e escreve o Java | [`CodeGenerator.java`](src/main/java/com/teoria_computacao/av3/CodeGenerator.java) |

[`Compiler.java`](src/main/java/com/teoria_computacao/av3/Compiler.java) executa as etapas em ordem e para na primeira que encontrar erros.

### Erros encontrados

Este programa tem três erros:

```c
int x;
y = 20;
int x;
bool b = 3;
```

O compilador aponta todos de uma vez, com linha e coluna:

```
1. [Erro Semântico] Linha 2, Coluna 0: UNDECLARED_VARIABLE - Variável 'y' não foi declarada
2. [Erro Semântico] Linha 3, Coluna 0: REDECLARED_VARIABLE - Variável 'x' já foi declarada (primeira declaração na linha 1)
3. [Erro Semântico] Linha 4, Coluna 0: TYPE_MISMATCH - Tipo incompatível: não é possível atribuir 'int' a variável do tipo 'bool'
```

## A linguagem

| Recurso | Sintaxe |
| --- | --- |
| Tipos | `int`, `double`, `bool` |
| Condição | `if (x > 10) { ... } else { ... }` |
| Repetição | `while`, `do { ... } while (...);`, `for (int i = 0; i < 10; i = i + 1)` |
| Saída | `printf("Total: ", x);` |
| Entrada | `scanf(x);`, um valor por linha |
| Comentários | `// uma linha` e `/* várias linhas */` |

Uma variável declarada sem valor começa em `0`, `0.0` ou `false`. Cada `printf` termina com uma quebra de linha.

**Operadores, da maior para a menor precedência:**

1. Unários: `+x`, `-x`, `!x`
2. `*`, `/`, `%`
3. `+`, `-`
4. `<`, `<=`, `>`, `>=`
5. `==`, `!=`
6. `&&`
7. `||`

AV3 não tem funções, vetores nem variáveis de texto.

## Gerar o executável

Com o Maven instalado, rode na pasta do projeto:

```
mvn clean package
```

O arquivo é criado em `target/av3-java-compiler-1.0-SNAPSHOT.jar`.

## Testes

```
mvn test
```

Os testes conferem a gramática e também executam o Java gerado, comparando o que ele imprime com o esperado. O GitHub Actions os roda no Windows, no Linux e no macOS.

## Grupo

- Gabriel Henrique de Santos Sousa
- Mariana Selene Fidelis da Silva
- Caique da Silva Miranda Santos
- Sergio Sacramento Souza Junior
- Ewerton Vinicius Turco
