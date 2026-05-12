package com.example.kmporbit.form.presentation

import com.example.kmporbit.form.domain.LoginResult
import com.example.kmporbit.form.domain.LoginValidator
import com.example.kmporbit.form.domain.SubmitLoginUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.orbitmvi.orbit.Container
import org.orbitmvi.orbit.ContainerHost
import org.orbitmvi.orbit.container

/**
 * LoginState —— 登录表单的状态
 *
 * 每个输入框都对应两个字段：
 *   - email / password           → 当前输入值
 *   - emailError / passwordError → 该字段的错误信息（null 就没错）
 *
 * 另外有：
 *   - isLoading   → 点了 Login 但后端还没返回
 *   - loginError  → 整体登录失败的错误（用户不存在、密码错误等）
 *
 * 派生属性 `canSubmit` 决定按钮是否可点：两个字段都合法 + 不在 loading 中。
 * UI 只要读这一个布尔就能控制按钮状态，不用自己拼逻辑。
 */
data class LoginState(
    val email: String = "",
    val password: String = "",
    val emailError: String? = null,
    val passwordError: String? = null,
    val isLoading: Boolean = false,
    val loginError: String? = null
) {
    val isEmailValid: Boolean get() = emailError == null && email.isNotBlank()
    val isPasswordValid: Boolean get() = passwordError == null && password.isNotBlank()
    val canSubmit: Boolean get() = isEmailValid && isPasswordValid && !isLoading
}

/**
 * ====== 重点：LoginSideEffect（一次性事件）======
 *
 * ## 什么是 SideEffect？
 * "一次性"指的是：发生一次、消费一次、不该在重组/旋屏时重放的事件。
 * 最典型的几种：**弹 Toast、导航跳转、播放震动/声音**。
 *
 * ## 为什么不塞进 state？
 * 如果把"登录成功"写成 `state.isLoginSuccess = true`：
 *   - 用户旋屏 → state 恢复 → UI 以为刚刚登录成功 → 又跳一次到首页 😱
 *   - 用户点"返回" → 回到登录页 → state 还是 true → 又跳出去
 * 本质上 state 描述"当前长什么样"，而"成功"是"刚刚发生了什么"，语义不同。
 *
 * ## Orbit 里怎么做？
 *   - ContainerHost 第二个泛型填 SideEffect 类型（这里是 LoginSideEffect）
 *   - VM 里用 `postSideEffect(...)` 发出
 *   - UI 里用 `viewModel.collectSideEffect { effect -> ... }` 订阅
 *   - 底层是一个热流，消费过的不会重放，符合"一次性"语义
 *
 * ## 对标手写 MVI
 *   手写 MVI：SharedFlow<Effect> + emitEffect(...)
 *   Orbit   ：postSideEffect(...)（Orbit 帮你管了流和生命周期）
 */
sealed class LoginSideEffect {
    data class LoginSuccess(val email: String) : LoginSideEffect()
}

/**
 * LoginViewModel —— 演示"表单校验 + postSideEffect"
 *
 * 注意 ContainerHost 的第二个泛型 **不再是 Nothing**，而是 LoginSideEffect。
 * 这告诉 Orbit："我这个 VM 会发一次性事件"。
 */
class LoginViewModel(
    private val submitLoginUseCase: SubmitLoginUseCase = SubmitLoginUseCase(),
    private val validator: LoginValidator = LoginValidator()
) : ContainerHost<LoginState, LoginSideEffect> {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override val container: Container<LoginState, LoginSideEffect> =
        scope.container(LoginState())

    /**
     * 输入实时校验：每次 onValueChange 都会调这里。
     * 如果当前是空串就不显示错误（避免用户刚打开页面就看到一堆红）。
     * 任何一次输入都会清掉 loginError，因为用户正在修正，之前的失败提示不再相关。
     */
    fun updateEmail(email: String) = intent {
        val result = validator.validateEmail(email)
        val error = if (email.isBlank() || result.isEmpty) null else result.error
        reduce { state.copy(email = email, emailError = error, loginError = null) }
    }

    fun updatePassword(password: String) = intent {
        val result = validator.validatePassword(password)
        val error = if (password.isBlank() || result.isEmpty) null else result.error
        reduce { state.copy(password = password, passwordError = error, loginError = null) }
    }

    /**
     * 提交登录：最核心的方法
     *
     * 流程：
     *   1) 校验 canSubmit（保护：理论上按钮已经 disable 了，但防御性再查一遍）
     *   2) 置 isLoading = true，清老错误 → UI 显示 loading
     *   3) 调 UseCase（这是个 suspend 函数，intent 块里可以直接 await）
     *   4) 按 sealed class 三个分支分别处理：
     *        - Success         → 关 loading + **postSideEffect 通知 UI 跳页**
     *        - Failure         → 关 loading + loginError 写到 state
     *        - ValidationError → 关 loading + 把错误写回对应字段
     *   5) catch 兜底：关 loading + 通用错误
     */
    fun submit() = intent {
        if (!state.canSubmit) return@intent

        val email = state.email
        val password = state.password

        reduce { state.copy(isLoading = true, loginError = null) }

        try {
            when (val result = submitLoginUseCase(email, password)) {
                is LoginResult.Success -> {
                    reduce { state.copy(isLoading = false, loginError = null) }
                    // 关键点：成功不写进 state，而是发一个 SideEffect
                    postSideEffect(LoginSideEffect.LoginSuccess(email))
                }
                is LoginResult.Failure -> {
                    reduce { state.copy(isLoading = false, loginError = result.message) }
                }
                is LoginResult.ValidationError -> {
                    reduce {
                        state.copy(
                            isLoading = false,
                            emailError = result.validation.emailResult.error,
                            passwordError = result.validation.passwordResult.error
                        )
                    }
                }
            }
        } catch (e: Exception) {
            reduce { state.copy(isLoading = false, loginError = "登录失败: ${e.message}") }
        }
    }

    fun clearError() = intent {
        reduce { state.copy(loginError = null) }
    }

    /**
     * 注销后重置整个表单：用 `LoginState()` 整体替换。
     * 这比逐个字段 copy 简洁，一行搞定所有字段归零。
     */
    fun reset() = intent {
        reduce { LoginState() }
    }

    fun clear() {
        scope.cancel()
    }
}
