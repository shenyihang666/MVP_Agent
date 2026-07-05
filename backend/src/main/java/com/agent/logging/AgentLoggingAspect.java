package com.agent.logging;

import java.util.Arrays;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 记录关键 Agent 方法入口/出口的 AOP 切面。
提供结构化日志用于调试和可观测性。
 */
@Aspect
@Component
public class AgentLoggingAspect {

    private static final Logger log = LoggerFactory.getLogger(AgentLoggingAspect.class);

    // ---- 切入点 ----

    @Pointcut("execution(* com.agent.controller..*(..))")
    public void controllerLayer() {}

    @Pointcut("execution(* com.agent.service..*(..))")
    public void serviceLayer() {}

    @Pointcut("execution(* com.agent.runtime.AgentLoop.*(..))")
    public void agentLoopMethods() {}

    @Pointcut("execution(* com.agent.tool.ToolExecutor.execute(..))")
    public void toolExecution() {}

    // ---- 通知 ----

    @Around("serviceLayer() || agentLoopMethods() || toolExecution()")
    public Object logAround(ProceedingJoinPoint joinPoint) throws Throwable {
        var methodName = joinPoint.getSignature().toShortString();
        var args = joinPoint.getArgs();

        // 不要记录完整的消息内容（过于冗长），仅记录类型/摘要。
        var argsSummary = Arrays.stream(args)
                .map(a -> a != null ? a.getClass().getSimpleName() : "null")
                .toList();

        log.debug("→ {} | args={}", methodName, argsSummary);
        long start = System.currentTimeMillis();

        try {
            Object result = joinPoint.proceed();
            long elapsed = System.currentTimeMillis() - start;
            log.debug("← {} | {}ms | result={}",
                    methodName, elapsed,
                    result != null ? result.getClass().getSimpleName() : "void");
            return result;
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - start;
            log.error("✗ {} | {}ms | {}: {}",
                    methodName, elapsed, e.getClass().getSimpleName(), e.getMessage());
            throw e;
        }
    }
}
