
package com.campus.club.common;

import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import com.campus.club.common.exception.GlobalExceptionHandler;
import com.campus.club.common.response.ApiResponse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import static org.hamcrest.Matchers.nullValue;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * S2 公共基础设施自动化测试。
 */
class CommonInfrastructureTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .standaloneSetup(
                        new TestController()
                )
                .setControllerAdvice(
                        new GlobalExceptionHandler()
                )
                .build();
    }

    /**
     * 测试正常响应结构。
     */
    @Test
    void shouldReturnSuccessResponse() throws Exception {

        mockMvc.perform(
                        get("/test/success")
                )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.code").value("OK")
                )
                .andExpect(
                        jsonPath("$.message").value("操作成功")
                )
                .andExpect(
                        jsonPath("$.data.name").value("测试数据")
                );
    }

    /**
     * 测试业务异常及报名满额错误码。
     */
    @Test
    void shouldHandleBusinessException() throws Exception {

        mockMvc.perform(
                        get("/test/full")
                )
                .andExpect(status().isConflict())
                .andExpect(
                        jsonPath("$.code").value("E07")
                )
                .andExpect(
                        jsonPath("$.message")
                                .value("活动报名名额已满")
                )
                .andExpect(
                        jsonPath("$.data").value(nullValue())
                );
    }

    /**
     * 测试越权异常及敏感信息保护。
     */
    @Test
    void shouldHandleForbiddenException() throws Exception {

        mockMvc.perform(
                        get("/test/forbidden")
                )
                .andExpect(status().isForbidden())
                .andExpect(
                        jsonPath("$.code").value("E03")
                )
                .andExpect(
                        jsonPath("$.message")
                                .value(ErrorCode.E03.getMessage())
                )
                .andExpect(
                        jsonPath("$.data").value(nullValue())
                );
    }

    /**
     * 测试请求参数校验。
     */
    @Test
    void shouldRejectInvalidRequest() throws Exception {

        mockMvc.perform(
                        post("/test/validation")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "name": ""
                                        }
                                        """)
                )
                .andExpect(status().isBadRequest())
                .andExpect(
                        jsonPath("$.code").value("E02")
                )
                .andExpect(
                        jsonPath("$.message")
                                .value("请求参数校验失败：name")
                );
    }

    /**
     * 测试非法 JSON。
     */
    @Test
    void shouldRejectMalformedJson() throws Exception {

        mockMvc.perform(
                        post("/test/validation")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("{invalid")
                )
                .andExpect(status().isBadRequest())
                .andExpect(
                        jsonPath("$.code").value("E02")
                );
    }

    /**
     * 测试合法参数。
     */
    @Test
    void shouldAcceptValidRequest() throws Exception {

        mockMvc.perform(
                        post("/test/validation")
                                .contentType(
                                        MediaType.APPLICATION_JSON
                                )
                                .content("""
                                        {
                                            "name": "模拟社团"
                                        }
                                        """)
                )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.code").value("OK")
                )
                .andExpect(
                        jsonPath("$.data.name")
                                .value("模拟社团")
                );
    }

    /**
     * 测试系统异常及内部信息保护。
     */
    @Test
    void shouldHideUnexpectedExceptionDetails()
            throws Exception {

        mockMvc.perform(
                        get("/test/system-error")
                )
                .andExpect(
                        status().isInternalServerError()
                )
                .andExpect(
                        jsonPath("$.code").value("E08")
                )
                .andExpect(
                        jsonPath("$.message")
                                .value(ErrorCode.E08.getMessage())
                )
                .andExpect(
                        jsonPath("$.data").value(nullValue())
                );
    }

    /**
     * 测试专用 Controller。
     *
     * 仅存在于测试环境中，
     * 不会进入正式运行的应用。
     */
    @RestController
    @RequestMapping("/test")
    public static class TestController {

        @GetMapping("/success")
        public ApiResponse<Map<String, String>> success() {

            return ApiResponse.success(
                    Map.of("name", "测试数据")
            );
        }

        @GetMapping("/full")
        public ApiResponse<Void> full() {

            throw new BusinessException(ErrorCode.E07);
        }

        @GetMapping("/forbidden")
        public ApiResponse<Void> forbidden() {

            throw new BusinessException(
                    ErrorCode.E03,
                    "内部权限判断详情"
            );
        }

        @PostMapping("/validation")
        public ApiResponse<TestRequest> validation(
                @Valid @RequestBody TestRequest request
        ) {

            return ApiResponse.success(request);
        }

        @GetMapping("/system-error")
        public ApiResponse<Void> systemError() {

            throw new IllegalStateException(
                    "内部异常详情，不应返回客户端"
            );
        }
    }

    /**
     * 测试专用 DTO。
     */
    public record TestRequest(

            @NotBlank(message = "名称不能为空")
            String name

    ) {
    }
}
