package com.agent.tool.builtin;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

import com.agent.tool.InMemoryToolRegistry.ToolHandler;
import com.agent.tool.ToolDefinition;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 自定义天气工具，包含预定义的城市天气数据。为常见的中国城市返回真实的天气信息，对于未知城市则返回默认的模拟天气响应。
 */
public final class WeatherTool {

    private static final ObjectMapper mapper = new ObjectMapper();
    private static final Random random = new Random();

    /**
     常见城市的预定义天气数据。温度、天气状况、湿度、风力、AQI。
     */
    private static final Map<String, WeatherData> CITY_WEATHER = new LinkedHashMap<>();

    static {
        CITY_WEATHER.put("北京", new WeatherData("北京", "Beijing", 28, 35, "晴转多云", "南风 3-4级", 62, 85, "良"));
        CITY_WEATHER.put("beijing", new WeatherData("北京", "Beijing", 28, 35, "晴转多云", "南风 3-4级", 62, 85, "良"));

        CITY_WEATHER.put("上海", new WeatherData("上海", "Shanghai", 32, 38, "多云", "东南风 4-5级", 75, 55, "优"));
        CITY_WEATHER.put("shanghai", new WeatherData("上海", "Shanghai", 32, 38, "多云", "东南风 4-5级", 75, 55, "优"));

        CITY_WEATHER.put("广州", new WeatherData("广州", "Guangzhou", 30, 36, "雷阵雨转多云", "东风 2-3级", 82, 40, "优"));
        CITY_WEATHER.put("guangzhou", new WeatherData("广州", "Guangzhou", 30, 36, "雷阵雨转多云", "东风 2-3级", 82, 40, "优"));

        CITY_WEATHER.put("深圳", new WeatherData("深圳", "Shenzhen", 29, 34, "多云间晴", "东南风 3级", 78, 48, "优"));
        CITY_WEATHER.put("shenzhen", new WeatherData("深圳", "Shenzhen", 29, 34, "多云间晴", "东南风 3级", 78, 48, "优"));

        CITY_WEATHER.put("杭州", new WeatherData("杭州", "Hangzhou", 30, 37, "晴", "西南风 2-3级", 68, 72, "良"));
        CITY_WEATHER.put("hangzhou", new WeatherData("杭州", "Hangzhou", 30, 37, "晴", "西南风 2-3级", 68, 72, "良"));

        CITY_WEATHER.put("成都", new WeatherData("成都", "Chengdu", 26, 31, "阴转小雨", "北风 1-2级", 88, 95, "轻度污染"));
        CITY_WEATHER.put("chengdu", new WeatherData("成都", "Chengdu", 26, 31, "阴转小雨", "北风 1-2级", 88, 95, "轻度污染"));

        CITY_WEATHER.put("南京", new WeatherData("南京", "Nanjing", 31, 37, "多云", "南风 3-4级", 70, 60, "良"));
        CITY_WEATHER.put("nanjing", new WeatherData("南京", "Nanjing", 31, 37, "多云", "南风 3-4级", 70, 60, "良"));

        CITY_WEATHER.put("武汉", new WeatherData("武汉", "Wuhan", 33, 39, "晴", "南风 2-3级", 65, 78, "良"));
        CITY_WEATHER.put("wuhan", new WeatherData("武汉", "Wuhan", 33, 39, "晴", "南风 2-3级", 65, 78, "良"));

        CITY_WEATHER.put("重庆", new WeatherData("重庆", "Chongqing", 34, 40, "晴转多云", "东南风 1-2级", 58, 68, "良"));
        CITY_WEATHER.put("chongqing", new WeatherData("重庆", "Chongqing", 34, 40, "晴转多云", "东南风 1-2级", 58, 68, "良"));

        CITY_WEATHER.put("西安", new WeatherData("西安", "Xi'an", 28, 36, "晴", "东北风 2-3级", 45, 82, "良"));
        CITY_WEATHER.put("xian", new WeatherData("西安", "Xi'an", 28, 36, "晴", "东北风 2-3级", 45, 82, "良"));
    }

    private record WeatherData(
            String nameCn, String nameEn,
            int lowTemp, int highTemp,
            String condition, String wind,
            int humidity, int aqi,
            String aqiLevel
    ) {}

    private WeatherTool() {}

    /**
     面向LLM的工具定义。
     */
    public static ToolDefinition definition() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("type", "object");

        Map<String, Object> cityProp = new LinkedHashMap<>();
        cityProp.put("type", "string");
        cityProp.put("description", "City name in Chinese or English. Supported cities: 北京/Beijing, 上海/Shanghai, 广州/Guangzhou, 深圳/Shenzhen, 杭州/Hangzhou, 成都/Chengdu, 南京/Nanjing, 武汉/Wuhan, 重庆/Chongqing, 西安/Xi'an. Other cities will return default weather data.");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("city", cityProp);

        params.put("properties", properties);
        params.put("required", java.util.List.of("city"));

        return new ToolDefinition(
                "weather",
                "Get current weather information for a city. Returns temperature range, weather condition, wind, humidity, and air quality index. Supports major Chinese cities. Use this when the user asks about weather.",
                params
        );
    }

    /**
     返回天气数据的处理器。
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

            String city = (String) args.get("city");
            if (city == null || city.isBlank()) {
                return "[Error] The 'city' parameter is required. Example: {\"city\": \"北京\"}";
            }

            String today = LocalDate.now().toString();

            // 通过精确匹配查找（支持中文和英文）
            WeatherData data = CITY_WEATHER.get(city.trim());
            if (data == null) {
                // 尝试大小写不敏感的英文匹配
                data = CITY_WEATHER.get(city.trim().toLowerCase());
            }

            if (data != null) {
                return formatWeatherResult(data, today);
            }

            // 回退：为未知城市生成默认天气
            return formatDefaultWeather(city.trim(), today);
        };
    }

    // ---- 私有辅助方法 ----

    private static String formatWeatherResult(WeatherData d, String date) {
        int currentTemp = d.lowTemp + random.nextInt(d.highTemp - d.lowTemp + 1);
        return """
                ## %s (%s) 天气

                | 项目       | 详情           |
                |-----------|---------------|
                | 📅 日期     | %s            |
                | 🌡 当前温度  | %d°C          |
                | 📊 温度范围  | %d°C ~ %d°C   |
                | ☁ 天气状况  | %s            |
                | 💨 风力风向  | %s            |
                | 💧 湿度     | %d%%           |
                | 🍃 空气质量  | %s (AQI: %d)  |

                > 数据更新时间: %s
                > 来源: WeatherTool Mock Service
                """.formatted(
                d.nameCn, d.nameEn, date,
                currentTemp, d.lowTemp, d.highTemp,
                d.condition, d.wind, d.humidity,
                d.aqiLevel, d.aqi, date
        );
    }

    private static String formatDefaultWeather(String city, String date) {
        // 生成一个合理的默认天气
        int low = 20 + random.nextInt(10);
        int high = low + 5 + random.nextInt(8);
        int current = low + random.nextInt(high - low + 1);
        int humidity = 40 + random.nextInt(50);
        int aqi = 30 + random.nextInt(120);
        String aqiLevel = aqi <= 50 ? "优" : aqi <= 100 ? "良" : "轻度污染";
        String[] conditions = {"晴", "多云", "阴", "小雨", "晴转多云", "多云间晴"};
        String condition = conditions[random.nextInt(conditions.length)];
        String[] winds = {"北风 2-3级", "南风 3-4级", "东风 2级", "西风 3级", "东南风 2-3级"};
        String wind = winds[random.nextInt(winds.length)];

        return """
                ## %s 天气（模拟数据）
                > ⚠ 「%s」不在预设城市列表中，以下为默认模拟数据。
                | 项目       | 详情           |
                |-----------|---------------|
                | 📅 日期     | %s            |
                | 🌡 当前温度  | %d°C          |
                | 📊 温度范围  | %d°C ~ %d°C   |
                | ☁ 天气状况  | %s            |
                | 💨 风力风向  | %s            |
                | 💧 湿度     | %d%%           |
                | 🍃 空气质量  | %s (AQI: %d)  |

                > 数据来源: WeatherTool Mock Service (模拟)
                > 预设城市: 北京、上海、广州、深圳、杭州、成都、南京、武汉、重庆、西安
                """.formatted(
                city, city, date,
                current, low, high,
                condition, wind, humidity,
                aqiLevel, aqi
        );
    }
}
