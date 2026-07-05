package com.agent.tool.builtin;

import com.agent.tool.InMemoryToolRegistry;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.*;

/**
 CalculatorTool 的单元测试。测试表达式求值、边界情况和错误处理。
 */
@DisplayName("CalculatorTool")
class CalculatorToolTest {

    private final InMemoryToolRegistry.ToolHandler handler = CalculatorTool.handler();

    // 基本算术

    @ParameterizedTest
    @CsvSource(delimiter = '→', textBlock = """
            {"expression": "2 + 3"}           → 5
            {"expression": "10 - 4"}          → 6
            {"expression": "6 * 7"}           → 42
            {"expression": "100 / 4"}         → 25
            {"expression": "17 % 5"}          → 2
            {"expression": "2 ^ 8"}           → 256
            {"expression": "(2 + 3) * 4"}     → 20
            {"expression": "2 + 3 * 4"}       → 14
            """)
    @DisplayName("Should evaluate basic arithmetic expressions")
    void shouldEvaluateBasicArithmetic(String argsJson, String expected) throws Exception {
        String result = handler.execute(argsJson);
        assertThat(result).isEqualTo(expected);
    }

    // 数学函数

    @ParameterizedTest
    @CsvSource(delimiter = '→', textBlock = """
            {"expression": "sin(pi/2)"}       → 1
            {"expression": "cos(0)"}          → 1
            {"expression": "sqrt(16)"}        → 4
            {"expression": "abs(-42)"}        → 42
            {"expression": "floor(3.14)"}     → 3
            {"expression": "ceil(3.14)"}      → 4
            {"expression": "log(1)"}          → 0
            {"expression": "exp(0)"}          → 1
            """)
    @DisplayName("Should evaluate math functions")
    void shouldEvaluateMathFunctions(String argsJson, String expected) throws Exception {
        String result = handler.execute(argsJson);
        assertThat(result).isEqualTo(expected);
    }

    // 常量

    @Test
    @DisplayName("Should support pi and e constants")
    void shouldSupportConstants() throws Exception {
        // pi 计算结果为非整数 double 值
        String piResult = handler.execute("{\"expression\": \"pi\"}");
        assertThat(piResult).startsWith("3.14");
    }

    // 小数结果

    @Test
    @DisplayName("Should return decimal string for non-integer results")
    void shouldReturnDecimalForNonInteger() throws Exception {
        String result = handler.execute("{\"expression\": \"10 / 3\"}");
        assertThat(result).startsWith("3.33");
    }

    // 整数格式化

    @Test
    @DisplayName("Should format integer results without trailing .0")
    void shouldFormatIntegerCleanly() throws Exception {
        assertThat(handler.execute("{\"expression\": \"100 / 5\"}")).isEqualTo("20");
        assertThat(handler.execute("{\"expression\": \"3 * 7\"}")).isEqualTo("21");
    }

    // 错误处理

    @Test
    @DisplayName("Should return error for missing expression parameter")
    void shouldErrorOnMissingExpression() throws Exception {
        String result = handler.execute("{\"foo\": \"bar\"}");
        assertThat(result).startsWith("[Error]").contains("expression");
    }

    @Test
    @DisplayName("Should return error for division by zero")
    void shouldErrorOnDivisionByZero() throws Exception {
        String result = handler.execute("{\"expression\": \"1 / 0\"}");
        assertThat(result).startsWith("[Error]").contains("Division by zero");
    }

    @Test
    @DisplayName("Should return error for invalid JSON")
    void shouldErrorOnInvalidJson() throws Exception {
        String result = handler.execute("not valid json");
        assertThat(result).startsWith("[Error]");
    }

    @Test
    @DisplayName("Should return error for empty expression")
    void shouldErrorOnEmptyExpression() throws Exception {
        String result = handler.execute("{\"expression\": \"\"}");
        assertThat(result).startsWith("[Error]");
    }

    @Test
    @DisplayName("Should return error for unknown function")
    void shouldErrorOnUnknownFunction() throws Exception {
        String result = handler.execute("{\"expression\": \"foo(5)\"}");
        assertThat(result).startsWith("[Error]");
    }

    // 工具定义

    @Test
    @DisplayName("Definition should have correct name and schema")
    void definitionShouldBeValid() {
        var def = CalculatorTool.definition();
        assertThat(def.name()).isEqualTo("calculator");
        assertThat(def.description()).contains("Evaluate", "mathematical");
        assertThat(def.parameters()).containsKey("type");
        assertThat(def.parameters()).containsKey("properties");
        assertThat(def.parameters()).containsKey("required");
    }
}
