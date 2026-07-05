package com.agent.tool.builtin;

import java.util.LinkedHashMap;
import java.util.Map;

import com.agent.tool.InMemoryToolRegistry.ToolHandler;
import com.agent.tool.ToolDefinition;
import com.fasterxml.jackson.databind.ObjectMapper;

import net.objecthunter.exp4j.ExpressionBuilder;
import net.objecthunter.exp4j.function.Function;
import net.objecthunter.exp4j.function.Functions;

/**
 基于exp4j的计算器工具。支持：+、-、*、/、%、^、() 以及内置数学函数（sin、cos、tan、sqrt、log、abs、exp、floor、ceil等）。
 */
public final class CalculatorTool {

    private static final ObjectMapper mapper = new ObjectMapper();

    private CalculatorTool() {}

    /**
     LLM的工具定义。
     */
    public static ToolDefinition definition() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("type", "object");

        Map<String, Object> exprProp = new LinkedHashMap<>();
        exprProp.put("type", "string");
        exprProp.put("description", "A mathematical expression to evaluate. Supports + - * / % ^ () and functions: sin, cos, tan, sqrt, log, log10, log2, abs, exp, floor, ceil, sinh, cosh, tanh, asin, acos, atan, cbrt, signum. Example: '2 + 3 * sin(pi/2)'");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("expression", exprProp);

        params.put("properties", properties);
        params.put("required", java.util.List.of("expression"));

        return new ToolDefinition(
                "calculator",
                "Evaluate a mathematical expression. Supports basic arithmetic (+, -, *, /, %, ^, parentheses) and math functions like sin, cos, tan, sqrt, log, abs, exp, floor, ceil, etc. Use the constant 'pi' and 'e' for π and Euler's number.",
                params
        );
    }

    /**
     执行计算器表达式的处理程序。
     */
    public static ToolHandler handler() {
        return argumentsJson -> {
            Map<String, Object> args;
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> parsed = mapper.readValue(argumentsJson, Map.class);
                args = parsed;
            } catch (Exception e) {
                return "[Error] Invalid arguments JSON: " + e.getMessage();
            }

            String expression = (String) args.get("expression");
            if (expression == null || expression.isBlank()) {
                return "[Error] The 'expression' parameter is required. Example: {\"expression\": \"2 + 3 * 4\"}";
            }

            // 修剪与清理
            expression = expression.trim();

            try {
                var builder = new ExpressionBuilder(expression)
                        .variable("pi")
                        .variable("e");

                // 注册exp4j的常用内置数学函数
                String[] funcNames = {"sin", "cos", "tan", "sqrt", "log", "log10", "log2",
                        "abs", "exp", "floor", "ceil", "sinh", "cosh", "tanh",
                        "asin", "acos", "atan", "cbrt", "signum"};
                for (String name : funcNames) {
                    Function f = Functions.getBuiltinFunction(name);
                    if (f != null) builder.function(f);
                }

                var exp = builder.build()
                        .setVariable("pi", Math.PI)
                        .setVariable("e", Math.E);

                double result = exp.evaluate();

                // 验证结果
                if (Double.isNaN(result)) {
                    return "[Error] Result is NaN (Not a Number). Check your expression for invalid operations like 0/0 or sqrt of a negative number.";
                }
                if (Double.isInfinite(result)) {
                    return "[Error] Result is infinite. This usually means division by zero or an overflow.";
                }

                // 格式化：对于整数结果，移除末尾的.0
                if (result == Math.floor(result) && !Double.isInfinite(result)) {
                    return String.valueOf((long) result);
                }
                return String.valueOf(result);

            } catch (net.objecthunter.exp4j.tokenizer.UnknownFunctionOrVariableException e) {
                return "[Error] Unknown function or variable: " + e.getMessage()
                        + ". Supported functions: sin, cos, tan, sqrt, log, log10, log2, abs, exp, floor, ceil, sinh, cosh, tanh, asin, acos, atan, cbrt, signum. Supported constants: pi, e.";
            } catch (IllegalArgumentException e) {
                // exp4j将许多错误包装为IllegalArgumentException
                String msg = e.getMessage();
                if (msg != null) {
                    if (msg.contains("Division by zero")) {
                        return "[Error] Division by zero is not allowed. Check your expression.";
                    }
                    if (msg.contains("Invalid number of operands") || msg.contains("operand")) {
                        return "[Error] Invalid expression syntax: " + msg + ". Make sure operators have the correct number of operands.";
                    }
                    if (msg.contains("Mismatched parentheses") || msg.contains("parentheses")) {
                        return "[Error] Mismatched parentheses. Check that all opening '(' have a matching closing ')'.";
                    }
                    if (msg.contains("empty") || msg.contains("Empty")) {
                        return "[Error] Empty expression. Please provide a valid mathematical expression.";
                    }
                }
                return "[Error] Invalid expression: " + (msg != null ? msg : "unknown error")
                        + ". Example of valid expression: '2 + 3 * 4' or 'sin(pi/2) + sqrt(16)'";
            } catch (ArithmeticException e) {
                return "[Error] Arithmetic error: " + e.getMessage();
            } catch (Exception e) {
                return "[Error] Unexpected error evaluating expression: " + e.getMessage();
            }
        };
    }
}
