package com.agent.tool.builtin;

import com.agent.tool.InMemoryToolRegistry;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * WeatherTool 的单元测试。
 */
@DisplayName("WeatherTool")
class WeatherToolTest {

    private final InMemoryToolRegistry.ToolHandler handler = WeatherTool.handler();

    @Test
    @DisplayName("Should return weather for 北京 (Chinese)")
    void shouldReturnBeijingChinese() throws Exception {
        String result = handler.execute("{\"city\": \"北京\"}");
        assertThat(result).contains("北京", "天气", "晴", "温度");
    }

    @Test
    @DisplayName("Should return weather for Beijing (English)")
    void shouldReturnBeijingEnglish() throws Exception {
        String result = handler.execute("{\"city\": \"beijing\"}");
        assertThat(result).contains("北京", "天气");
    }

    @Test
    @DisplayName("Should return weather for 上海")
    void shouldReturnShanghai() throws Exception {
        String result = handler.execute("{\"city\": \"上海\"}");
        assertThat(result).contains("上海", "天气");
    }

    @Test
    @DisplayName("Should return weather for 广州")
    void shouldReturnGuangzhou() throws Exception {
        String result = handler.execute("{\"city\": \"广州\"}");
        assertThat(result).contains("广州", "雷阵雨");
    }

    @Test
    @DisplayName("Should return weather for 深圳")
    void shouldReturnShenzhen() throws Exception {
        String result = handler.execute("{\"city\": \"深圳\"}");
        assertThat(result).contains("深圳", "天气");
    }

    @Test
    @DisplayName("Should return weather for 杭州")
    void shouldReturnHangzhou() throws Exception {
        String result = handler.execute("{\"city\": \"杭州\"}");
        assertThat(result).contains("杭州", "天气");
    }

    @Test
    @DisplayName("Should return weather for 成都")
    void shouldReturnChengdu() throws Exception {
        String result = handler.execute("{\"city\": \"成都\"}");
        assertThat(result).contains("成都", "小雨");
    }

    @Test
    @DisplayName("Should include weather details (date, temp, wind, humidity, AQI)")
    void shouldIncludeAllFields() throws Exception {
        String result = handler.execute("{\"city\": \"南京\"}");
        assertThat(result).contains("日期", "当前温度", "温度范围", "天气状况", "风力风向", "湿度", "空气质量", "AQI");
    }

    @Test
    @DisplayName("Should return default mock for unknown city")
    void shouldReturnDefaultForUnknownCity() throws Exception {
        String result = handler.execute("{\"city\": \"火星\"}");
        assertThat(result).contains("火星", "模拟数据", "不在预设城市列表中");
    }

    @Test
    @DisplayName("Should return error for missing city parameter")
    void shouldErrorOnMissingCity() throws Exception {
        String result = handler.execute("{\"foo\": \"bar\"}");
        assertThat(result).startsWith("[Error]").contains("city");
    }

    @Test
    @DisplayName("Should return error for blank city")
    void shouldErrorOnBlankCity() throws Exception {
        String result = handler.execute("{\"city\": \"\"}");
        assertThat(result).startsWith("[Error]");
    }

    @Test
    @DisplayName("Definition should have correct name and schema")
    void definitionShouldBeValid() {
        var def = WeatherTool.definition();
        assertThat(def.name()).isEqualTo("weather");
        assertThat(def.description()).contains("weather", "city");
        assertThat(def.parameters()).containsKey("required");
    }
}
