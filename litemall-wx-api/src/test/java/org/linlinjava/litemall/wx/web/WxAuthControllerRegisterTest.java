package org.linlinjava.litemall.wx.web;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.linlinjava.litemall.core.util.JacksonUtil;
import org.linlinjava.litemall.core.util.RegexUtil;
import org.linlinjava.litemall.db.domain.LitemallUser;
import org.linlinjava.litemall.db.service.LitemallUserService;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.runners.MockitoJUnitRunner;

import javax.servlet.http.HttpServletRequest;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Matchers.any;
import static org.mockito.Matchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户端注册接口手机号格式校验单测。
 *
 * <p>纯 JUnit4 + Mockito，不加载 Spring 上下文、不连数据库、不发短信；
 * 被测方法在触及 wxService/notifyService/couponAssignService 之前即返回，
 * 因此这些字段保持 null 即可。</p>
 */
@RunWith(MockitoJUnitRunner.class)
public class WxAuthControllerRegisterTest {

    @InjectMocks
    private WxAuthController controller;

    @Mock
    private LitemallUserService userService;

    @Mock
    private HttpServletRequest request;

    @Before
    public void setUp() {
        when(userService.queryByUsername(anyString())).thenReturn(Collections.<LitemallUser>emptyList());
        when(userService.queryByMobile(anyString())).thenReturn(Collections.<LitemallUser>emptyList());
    }

    @SuppressWarnings("unchecked")
    private Map<Object, Object> register(String body) {
        return (Map<Object, Object>) controller.register(body, request);
    }

    private String body(String username, String password, String mobile, String code) {
        Map<String, String> map = new LinkedHashMap<String, String>();
        map.put("username", username);
        map.put("password", password);
        map.put("mobile", mobile);
        map.put("code", code);
        return JacksonUtil.toJson(map);
    }

    @Test
    public void invalidMobileReturns707() {
        String[] samples = {
                "12000000000",
                "11000000000",
                "1380013800",
                "138001380000",
                "23800138000",
                "1380013800a"
        };
        for (String mobile : samples) {
            Map<Object, Object> result = register(body("user001", "pass123", mobile, "123456"));
            assertEquals("sample=" + mobile, 707, result.get("errno"));
            Object errmsg = result.get("errmsg");
            assertNotNull("sample=" + mobile, errmsg);
            assertTrue("sample=" + mobile, errmsg.toString().contains("手机号"));
        }
        verify(userService, never()).add(any(LitemallUser.class));
    }

    @Test
    public void validMobilePassesFormatCheck() {
        assertTrue(RegexUtil.isMobileRegister("13800138000"));
        assertTrue(RegexUtil.isMobileRegister("19912345678"));

        Map<Object, Object> result = register(body("user002", "pass123", "13800138000", "123456"));
        assertNotEquals(707, result.get("errno"));
        // 未写入验证码缓存，通过格式分支后应落在验证码错误分支
        assertEquals(703, result.get("errno"));
    }

    @Test
    public void blankOrMissingMobileReturns401() {
        String bodyMissing = "{\"username\":\"user003\",\"password\":\"pass123\",\"code\":\"123456\"}";
        String bodyEmpty = "{\"username\":\"user003\",\"password\":\"pass123\",\"mobile\":\"\",\"code\":\"123456\"}";
        String bodyNull = "{\"username\":\"user003\",\"password\":\"pass123\",\"mobile\":null,\"code\":\"123456\"}";

        String[] bodies = {bodyMissing, bodyEmpty, bodyNull};
        for (String body : bodies) {
            Map<Object, Object> result = register(body);
            assertEquals("body=" + body, 401, result.get("errno"));
            assertEquals("body=" + body, "参数不对", result.get("errmsg"));
            assertNotEquals("body=" + body, 707, result.get("errno"));
        }
    }

    @Test
    public void sharedSimpleMobileRegexUnchanged() {
        assertTrue(RegexUtil.isMobileSimple("12000000000"));
        assertFalse(RegexUtil.isMobileRegister("12000000000"));
    }

    @Test
    public void existingErrorCodesPreserved() {
        when(userService.queryByUsername("dupuser"))
                .thenReturn(Collections.singletonList(new LitemallUser()));
        Map<Object, Object> nameRegistered = register(body("dupuser", "pass123", "13800138000", "123456"));
        assertEquals(704, nameRegistered.get("errno"));

        when(userService.queryByMobile("13800138001"))
                .thenReturn(Collections.singletonList(new LitemallUser()));
        Map<Object, Object> mobileRegistered = register(body("user004", "pass123", "13800138001", "123456"));
        assertEquals(705, mobileRegistered.get("errno"));

        Map<Object, Object> captchaUnmatch = register(body("user005", "pass123", "13800138002", "123456"));
        assertEquals(703, captchaUnmatch.get("errno"));

        // 手机号已注册时，即便格式非法，也应先命中手机号重复（705），锁定"重复校验先于格式校验"的顺序
        when(userService.queryByMobile("12000000000"))
                .thenReturn(Collections.singletonList(new LitemallUser()));
        Map<Object, Object> invalidButRegistered = register(body("user006", "pass123", "12000000000", "123456"));
        assertEquals(705, invalidButRegistered.get("errno"));
    }
}
