package com.example.kmporbit.form.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import org.orbitmvi.orbit.compose.collectAsState
import org.orbitmvi.orbit.compose.collectSideEffect

/**
 * LoginScreen —— 登录表单视图，重点演示 collectSideEffect
 *
 * 页面有两个形态：
 *   - 登录前：LoginForm（输入邮箱密码）
 *   - 登录后：LoginSuccessScreen（欢迎 + 登出按钮）
 *
 * "是否已登录"用 UI 本地状态 loggedInEmail 保存。收到 LoginSuccess 副作用时写入，
 * 登出时清空。这里故意不写进 VM 的 state，目的就是演示：VM 只发"成功了"的一次性事件，
 * UI 决定怎么响应（这里是切界面；真实项目里可能是 navigator.navigate(home)）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    onBack: () -> Unit = {},
    viewModel: LoginViewModel = remember { LoginViewModel() }
) {
    DisposableEffect(viewModel) { onDispose { viewModel.clear() } }

    val state by viewModel.collectAsState()
    // UI 本地状态：已登录用户的邮箱。非空 → 显示欢迎页；为 null → 显示表单
    var loggedInEmail by remember { mutableStateOf<String?>(null) }

    // ====== 关键：订阅一次性事件 ======
    // collectSideEffect 的 block 只在事件到来时执行一次，重组不会重放，旋屏不会重放。
    // 所以登录成功后不会出现"回到登录页又被自动跳走"这种怪现象。
    viewModel.collectSideEffect { effect ->
        when (effect) {
            is LoginSideEffect.LoginSuccess -> loggedInEmail = effect.email
            // 将来再加事件只需多一个 when 分支；sealed class + when 会强制穷举
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Login Form") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        val successEmail = loggedInEmail
        if (successEmail != null) {
            // 已登录：显示欢迎页
            LoginSuccessScreen(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                email = successEmail,
                onLogout = {
                    loggedInEmail = null            // 清 UI 本地登录态
                    viewModel.reset()               // 通知 VM 把表单 state 重置
                }
            )
        } else {
            // 未登录：显示表单，把 state 的每个字段拆开传进去
            LoginForm(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                email = state.email,
                password = state.password,
                emailError = state.emailError,
                passwordError = state.passwordError,
                isLoading = state.isLoading,
                loginError = state.loginError,
                canSubmit = state.canSubmit,
                // 每次交互都回调 VM；单向数据流
                onEmailChange = { viewModel.updateEmail(it) },
                onPasswordChange = { viewModel.updatePassword(it) },
                onSubmit = { viewModel.submit() },
                onErrorDismiss = { viewModel.clearError() }
            )
        }
    }
}

@Composable
private fun LoginForm(
    modifier: Modifier = Modifier,
    email: String,
    password: String,
    emailError: String?,
    passwordError: String?,
    isLoading: Boolean,
    loginError: String?,
    canSubmit: Boolean,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onErrorDismiss: () -> Unit
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Login",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Orbit Form Validation Demo",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )

                Spacer(modifier = Modifier.height(32.dp))

                // 邮箱输入框：isError + supportingText 联动显示红框和错误文字
                OutlinedTextField(
                    value = email,
                    onValueChange = onEmailChange,
                    label = { Text("Email") },
                    isError = emailError != null,
                    supportingText = {
                        if (emailError != null) Text(emailError, color = MaterialTheme.colorScheme.error)
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 密码输入框：visualTransformation = PasswordVisualTransformation 让文字显示成圆点
                OutlinedTextField(
                    value = password,
                    onValueChange = onPasswordChange,
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    isError = passwordError != null,
                    supportingText = {
                        if (passwordError != null) Text(passwordError, color = MaterialTheme.colorScheme.error)
                        else Text("At least 6 characters")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(24.dp))

                // 提交按钮：enabled 直接读 canSubmit；loading 时用转圈替代文字
                Button(
                    onClick = onSubmit,
                    enabled = canSubmit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text(
                            text = "Login",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // 整体登录错误（比如用户不存在、密码错误）展示在按钮下方
                loginError?.let { error ->
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Demo: demo@example.com / 123456",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@Composable
private fun LoginSuccessScreen(
    modifier: Modifier = Modifier,
    email: String,
    onLogout: () -> Unit
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.size(80.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "✓",
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Login Successful!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Welcome, $email",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )

                Spacer(modifier = Modifier.height(32.dp))

                Button(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                    Text("Logout")
                }
            }
        }
    }
}
