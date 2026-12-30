package com.syllabiai.app.di

import com.syllabiai.app.data.ai.AiCourseService
import com.syllabiai.app.data.ai.GeminiDevCourseService
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AiModule {
    @Binds
    @Singleton
    abstract fun bindAiCourseService(impl: GeminiDevCourseService): AiCourseService
}
