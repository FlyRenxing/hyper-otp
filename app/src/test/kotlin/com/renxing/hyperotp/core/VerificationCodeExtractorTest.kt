package com.renxing.hyperotp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VerificationCodeExtractorTest {

    @Test
    fun extractsChineseVerificationCodes() {
        assertEquals("847291", VerificationCodeExtractor.extractCode("【支付宝】您的验证码是：847291，5分钟内有效。"))
        assertEquals("5281", VerificationCodeExtractor.extractCode("【微信】验证码5281，切勿泄露给他人。"))
        assertEquals("193847", VerificationCodeExtractor.extractCode("193847 是您的登录验证码，请勿告知他人。"))
        assertEquals("604921", VerificationCodeExtractor.extractCode("【工商银行】动态口令：604921，用于尾号8812转账确认。"))
        assertEquals("739204", VerificationCodeExtractor.extractCode("【阿里云】您正在登录，安全码 739204，10分钟有效。"))
        assertEquals("482910", VerificationCodeExtractor.extractCode("【京东】校验码为482910（30分钟内有效）"))
    }

    @Test
    fun extractsEnglishAndAppleOpenBubblesCodes() {
        assertEquals("492817", VerificationCodeExtractor.extractCode("Your Apple Account verification code is: 492817. Do not share it."))
        assertEquals("839201", VerificationCodeExtractor.extractCode("839201 is your Apple ID code. Don't share it."))
        assertEquals("519204", VerificationCodeExtractor.extractCode("G-519204 is your Google verification code."))
        assertEquals("382910", VerificationCodeExtractor.extractCode("Your verification code is 382-910"))
        assertEquals("748291", VerificationCodeExtractor.extractCode("Use 748 291 as your one-time passcode to sign in."))
        assertEquals("A8B9C2", VerificationCodeExtractor.extractCode("Your login code: A8B9C2"))
        assertEquals("9041", VerificationCodeExtractor.extractCode("Your OTP is 9041."))
    }

    @Test
    fun extractsBrandLabel() {
        val result = VerificationCodeExtractor.extract(
            text = "【OpenBubbles】您的验证码为 618293，请勿泄露",
            fallbackSender = "10690000",
        )
        assertEquals("618293", result?.code)
        assertEquals("OpenBubbles", result?.senderLabel)

        val fallback = VerificationCodeExtractor.extract(
            text = "Your verification code is 123456",
            fallbackSender = "Apple",
        )
        assertEquals("123456", fallback?.code)
        assertEquals("Apple", fallback?.senderLabel)
    }

    @Test
    fun ignoresNonVerificationMessages() {
        assertNull(VerificationCodeExtractor.extractCode("今晚7点吃饭，房间号 2048"))
        assertNull(VerificationCodeExtractor.extractCode("您的订单 20261216 已发货，共消费 ¥199.00"))
        assertNull(VerificationCodeExtractor.extractCode("Hello, call me back at 13800138000"))
        assertNull(VerificationCodeExtractor.extractCode("2026年12月16日账单金额 5200元"))
        assertNull(VerificationCodeExtractor.extractCode("验证码已失效，请重新获取"))
    }
}
