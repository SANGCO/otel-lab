package com.example.agent;

import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.matcher.ElementMatchers;

import java.lang.instrument.Instrumentation;
import java.sql.PreparedStatement;

public class SimpleJdbcAgent {

    // JVM 구동 시 main()보다 먼저 실행되는 진입점
    public static void premain(String agentArgs, Instrumentation inst) {
        System.out.println("\n[SimpleJdbcAgent] 🕵️‍♂️ 에이전트가 로드되었습니다! JDBC 쿼리 감시를 시작합니다.\n");

        new AgentBuilder.Default()
            // 타겟: PreparedStatement 인터페이스를 구현한 클래스들 (예: H2, MySQL의 PreparedStatement 구현체)
            .type(ElementMatchers.isSubTypeOf(PreparedStatement.class))
            .transform((builder, typeDescription, classLoader, module, protectionDomain) ->
                builder.visit(Advice.to(StringParameterInterceptor.class)
                    // 타겟 메서드: setString(int parameterIndex, String x)
                    .on(ElementMatchers.named("setString")
                            .and(ElementMatchers.takesArguments(int.class, String.class))))
            )
            .installOn(inst);
    }

    // 실제 바이트코드에 삽입될 인터셉터 로직
    public static class StringParameterInterceptor {
        
        // 대상 메서드(setString)가 실행되기 직전에 이 코드가 실행됨
        @Advice.OnMethodEnter
        public static void onEnter(
                @Advice.Argument(0) int index,
                // readOnly = false로 설정해야 파라미터 값을 변형할 수 있음
                @Advice.Argument(value = 1, readOnly = false) String value) {
            
            // 파라미터가 010-으로 시작하는 전화번호 형태라면?
            if (value != null && value.startsWith("010-")) {
                System.out.println("[SimpleJdbcAgent] 🚨 민감 정보 감지! 원본 데이터: " + value);
                // 값을 덮어씌움 (파라미터 변형)
                value = "010-****-**** (Agent Mod)";
                System.out.println("[SimpleJdbcAgent] 🛡️ 마스킹 완료: " + value);
            }
        }
    }
}
