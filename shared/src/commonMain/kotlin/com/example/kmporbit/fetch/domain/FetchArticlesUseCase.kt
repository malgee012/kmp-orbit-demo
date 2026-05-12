package com.example.kmporbit.fetch.domain

import kotlinx.coroutines.delay

/**
 * Article —— 文章数据模型
 */
data class Article(
    val id: Int,
    val title: String,
    val summary: String
)

/**
 * FetchArticlesUseCase —— 模拟"从网络拉一批文章"的用例
 *
 * 这里用 delay(1500) 装作网络请求；requestCount 是个 **演示用** 计数器，
 * 每第 3 次请求抛异常，方便你在 UI 上验证"失败态 + 重试"的流程。
 *
 * 真实项目里这里会是 Ktor 的 httpClient.get(...)、或 Retrofit 的接口调用。
 */
class FetchArticlesUseCase {

    private var requestCount = 0

    suspend operator fun invoke(): List<Article> {
        requestCount++
        delay(1500)     // 模拟 1.5s 的网络耗时

        // 演示失败：每 3 次请求失败一次，UI 上就能看到错误态
        if (requestCount % 3 == 0) {
            throw RuntimeException("网络连接超时，请重试")
        }

        return generateArticles()
    }

    /** 造点假数据：随机挑 5 个标题 */
    private fun generateArticles(): List<Article> {
        val titles = listOf(
            "Kotlin Multiplatform 入门指南",
            "Orbit-MVI 架构模式详解",
            "Compose Multiplatform 实战",
            "协程与异步编程",
            "KMP 项目最佳实践",
            "StateFlow vs SharedFlow",
            "ViewModel 生命周期管理",
            "跨平台 UI 开发技巧"
        )
        return titles.shuffled().take(5).mapIndexed { index, title ->
            Article(
                id = index + 1,
                title = title,
                summary = "这是关于「$title」的详细介绍，点击查看更多内容..."
            )
        }
    }
}
