# kmp-orbit-demo

基于 **Orbit-MVI 10.0.0** 的 Kotlin Multiplatform + Compose Multiplatform 示例工程。
对比 `kmp-mvi-demo`（手写 MVI）和 `kmp-mvikotlin-demo`（MVIKotlin 框架版），演示同一套业务用 Orbit DSL 怎么写。

## 环境

| 项           | 版本    |
|--------------|--------|
| Kotlin       | 2.1.0  |
| AGP          | 8.6.0  |
| Compose MP   | 1.7.1  |
| Orbit-MVI    | 10.0.0 |
| compileSdk   | 35     |
| minSdk       | 24     |
| JVM          | 17     |

> KMP `shared` 模块保留 Android + iOS 三个 target，但 `androidApp` 是唯一可运行入口。

## 运行

```bash
cd /Users/ml/Desktop/Baidu/MVI/kmp-orbit-demo
./gradlew :androidApp:installDebug
```

## 六个示例

| 编号 | 示例     | 演示点                                                                 |
|------|----------|-----------------------------------------------------------------------|
| 1    | Counter  | 最简 `ContainerHost` + `intent { reduce { } }` 写法                   |
| 2    | Todo     | 列表增删改 + 通过 `container(state) { init }` 在创建时预加载         |
| 3    | Timer    | 长任务：外部 `Job` + `scope.launch` 跑定时循环，内部 `intent` 写回   |
| 4    | Login    | 表单校验 + `postSideEffect` / `collectSideEffect` 一次性事件         |
| 5    | Fetch    | 异步取数：外部 `Job` 实现互斥（新请求取消旧请求）                    |
| 6    | Shop     | UseCase 三种场景：直接 Repository / 聚合 UseCases / 跨域 UseCase     |

## Orbit vs 手写 MVI 的概念对照

| 手写 MVI（kmp-mvi-demo）              | Orbit（本工程）                                     |
|---------------------------------------|-----------------------------------------------------|
| `abstract class MviViewModel<S, I>`   | `ContainerHost<State, SideEffect>`                  |
| `StateFlow<State>`                    | `container.stateFlow` / Compose `collectAsState()`  |
| `fun handleIntent(intent: Intent)`    | 直接暴露方法：`fun x() = intent { reduce { } }`     |
| `updateState { ... }`                 | `reduce { state.copy(...) }`                        |
| `init { handleIntent(Load) }`         | `scope.container(state) { reduce { ... } }` 的 init |
| `SharedFlow<Effect>` + `emitEffect`   | `postSideEffect(...)` + `collectSideEffect { }`     |
| `handleIntentExclusive("key") { }`    | 外部 `Job?` + `scope.launch`（Orbit 的 intent 串行） |

### 为什么需要外部 Job？

Orbit 的 intent 默认是**串行队列**：一次只跑一个 intent，后来的排队。
对于"新操作要**取消**旧操作"的场景（Timer 的 tick 循环、Fetch 的互斥加载、Shop 的 checkout），
把长任务写到 intent 里会阻塞整个队列，也没法从外部取消。

做法是把任务放到自己持有的 `CoroutineScope` + `Job` 上，内部再用 `intent { reduce }` 写回 state：

```kotlin
private var loadJob: Job? = null

fun loadArticles() {
    loadJob?.cancel()                  // 取消上一次
    loadJob = scope.launch {
        intent { reduce { state.copy(isLoading = true) } }
        try {
            val data = useCase()
            intent { reduce { state.copy(isLoading = false, data = data) } }
        } catch (e: Exception) {
            intent { reduce { state.copy(isLoading = false, error = e.message) } }
        }
    }
}
```

### KMP commonMain 的 ViewModel 生命周期

commonMain 没有 `androidx.lifecycle.ViewModel`，Orbit 的 `viewModelScope` 扩展也只在 android target。
所以每个 VM 自己持有 scope，在 Compose 的 `DisposableEffect` 里清理：

```kotlin
class FetchViewModel : ContainerHost<FetchState, Nothing> {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    override val container = scope.container(FetchState())
    fun clear() { scope.cancel() }
}

// Screen
DisposableEffect(viewModel) { onDispose { viewModel.clear() } }
```

## Counter 最小骨架

```kotlin
data class CounterState(val count: Int = 0)

class CounterViewModel : ContainerHost<CounterState, Nothing> {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    override val container: Container<CounterState, Nothing> = scope.container(CounterState())

    fun increment() = intent { reduce { state.copy(count = state.count + 1) } }
    fun reset()     = intent { reduce { state.copy(count = 0) } }

    fun clear() { scope.cancel() }
}

@Composable
fun CounterScreen(viewModel: CounterViewModel = remember { CounterViewModel() }) {
    DisposableEffect(viewModel) { onDispose { viewModel.clear() } }
    val state by viewModel.collectAsState()
    // ... UI
}
```

## SideEffect 示例（Login）

```kotlin
sealed class LoginSideEffect {
    data class LoginSuccess(val email: String) : LoginSideEffect()
}

class LoginViewModel : ContainerHost<LoginState, LoginSideEffect> {
    override val container = scope.container(LoginState())

    fun submit() = intent {
        // ...
        postSideEffect(LoginSideEffect.LoginSuccess(email))
    }
}

// Screen
viewModel.collectSideEffect { effect ->
    when (effect) {
        is LoginSideEffect.LoginSuccess -> navigateToHome(effect.email)
    }
}
```

导航 / Toast 这类**一次性事件**走 sideEffect，不要塞进 state，避免旋屏 / 重组时重放。

## UseCase 三种场景（Shop）

| 场景 | 判据                           | 写法                                              | 例子                    |
|------|-------------------------------|--------------------------------------------------|-------------------------|
| 1    | 纯 CRUD，无业务规则           | ViewModel 里直接调 Repository                    | `userRepository.getUser()` |
| 2    | 有规则，只被 1 个 VM 用       | 聚合成 `XxxUseCases` 数据类                      | `CartUseCases`          |
| 3    | 跨多个 Repository **写**      | 独立 UseCase 类                                  | `CheckoutUseCase`       |

**关键判据：这个操作写了几个域？**
只写一个域 → 归属那个域的聚合 UseCases；同时写多个域 → 抽成独立 UseCase。

## 目录结构

```
kmp-orbit-demo/
├── androidApp/                       # Android 入口
├── shared/
│   └── src/commonMain/kotlin/com/example/kmporbit/
│       ├── app/presentation/         # AppScreen（菜单 + 路由）
│       ├── platform/                 # expect/actual：Platform、BackHandler
│       ├── counter/                  # domain + presentation
│       ├── todo/
│       ├── timer/
│       ├── form/                     # Login + SideEffect 演示
│       ├── fetch/
│       └── shop/                     # UseCase 三种场景
└── gradle/libs.versions.toml         # Orbit 版本 / 依赖声明
```

每个 feature 统一两层：`domain/`（Model + Repository + UseCase）+ `presentation/`（ViewModel + Screen）。

## 与 kmp-mvi-demo 的差异

- **去掉 Intent sealed class**：Orbit 不需要把意图包装成 Intent 枚举，ViewModel 直接暴露方法
- **reduce 替代 updateState**：更聚焦于"状态变更"这一件事，外部副作用交给 `postSideEffect`
- **串行队列 + 手动互斥**：保护 state 读写的同时，需要取消语义时仍要用外部 Job
- **没有 `handleIntent` 总入口**：调用方直接 `viewModel.xxx()`，签名自描述
