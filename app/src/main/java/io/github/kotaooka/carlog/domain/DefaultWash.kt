package io.github.kotaooka.carlog.domain

import io.github.kotaooka.carlog.domain.model.WashKind

object DefaultWash {
    fun kinds(): List<WashKind> = listOf("洗車", "ワックス", "コーティング", "ガラスの撥水", "室内の掃除").mapIndexed { i, name -> WashKind(0, name, null, i) }
}
