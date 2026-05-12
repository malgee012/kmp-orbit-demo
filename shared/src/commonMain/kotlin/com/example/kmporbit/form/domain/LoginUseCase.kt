package com.example.kmporbit.form.domain

/**
 * LoginValidator —— 纯粹的"校验"逻辑
 *
 * 这里是 **同步、纯函数** 的业务规则，不涉及网络、不涉及 state，拎出来单独写：
 *   - 方便单测（不需要 Mock 任何东西）
 *   - 方便在 ViewModel 里"每次输入都实时校验"而不走 UseCase（UseCase 通常是 suspend）
 *
 * 两条规则：
 *   - email：空 → isEmpty；格式错 → 返回错误；否则 valid
 *   - password：空 → isEmpty；<6 位 → 返回错误；否则 valid
 */
class LoginValidator {
    fun validateEmail(email: String): ValidationResult = when {
        email.isBlank() -> ValidationResult(isEmpty = true)
        !isValidEmailFormat(email) -> ValidationResult(error = "邮箱格式不正确")
        else -> ValidationResult(isValid = true)
    }

    fun validatePassword(password: String): ValidationResult = when {
        password.isBlank() -> ValidationResult(isEmpty = true)
        password.length < 6 -> ValidationResult(error = "密码至少需要 6 位")
        else -> ValidationResult(isValid = true)
    }

    /** 整表校验：两个字段都 valid 才算整体 valid */
    fun validateForm(email: String, password: String): FormValidationResult {
        val emailResult = validateEmail(email)
        val passwordResult = validatePassword(password)
        return FormValidationResult(
            emailResult = emailResult,
            passwordResult = passwordResult,
            isValid = emailResult.isValid && passwordResult.isValid
        )
    }

    private fun isValidEmailFormat(email: String): Boolean =
        Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$").matches(email)
}

/** 单字段校验结果：3 个布尔区分 "合法 / 出错 / 空" 三种情况 */
data class ValidationResult(
    val isValid: Boolean = false,
    val isError: Boolean = false,
    val isEmpty: Boolean = false,
    val error: String? = null
)

/** 整表校验结果 */
data class FormValidationResult(
    val emailResult: ValidationResult,
    val passwordResult: ValidationResult,
    val isValid: Boolean
)

/**
 * SubmitLoginUseCase —— 真正"执行登录"的用例
 *
 * 职责：先校验 → 再请求（这里用 delay 模拟 1s 网络延迟）→ 返回结果。
 *
 * `suspend operator fun invoke(...)`：带 suspend 就能在 ViewModel 的 intent 里 await，
 * 写起来像普通函数调用，但实际是异步的。
 *
 * Demo 账号：`demo@example.com / 123456`
 */
class SubmitLoginUseCase(
    private val validator: LoginValidator = LoginValidator()
) {
    suspend operator fun invoke(email: String, password: String): LoginResult {
        val validation = validator.validateForm(email, password)
        if (!validation.isValid) return LoginResult.ValidationError(validation)

        kotlinx.coroutines.delay(1000)      // 模拟网络请求

        return when {
            email == "demo@example.com" && password == "123456" -> LoginResult.Success
            email == "demo@example.com" -> LoginResult.Failure("密码错误")
            else -> LoginResult.Failure("用户不存在")
        }
    }
}

/**
 * 登录结果的三种分支：成功 / 失败 / 校验没过
 *
 * `sealed class` 的好处：when 分支写完所有子类后不需要 else 分支，
 * 将来新增分支时编译器会提醒"哪些 when 没覆盖到"。
 */
sealed class LoginResult {
    data object Success : LoginResult()
    data class Failure(val message: String) : LoginResult()
    data class ValidationError(val validation: FormValidationResult) : LoginResult()
}
