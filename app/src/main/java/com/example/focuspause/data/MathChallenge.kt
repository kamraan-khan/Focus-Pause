package com.example.focuspause.data

import kotlin.random.Random

data class MathChallenge(
    val question: String,
    val correctAnswer: Int
) {
    companion object {
        fun generate(): MathChallenge {
            val operations = listOf("+", "-", "×")
            val operation = operations.random()
            
            val num1 = Random.nextInt(5, 100)
            val num2 = Random.nextInt(5, 100)
            
            val (question, answer) = when (operation) {
                "+" -> "$num1 + $num2" to (num1 + num2)
                "-" -> {
                    val larger = maxOf(num1, num2)
                    val smaller = minOf(num1, num2)
                    "$larger - $smaller" to (larger - smaller)
                }
                "×" -> {
                    val smallNum1 = Random.nextInt(5, 20)
                    val smallNum2 = Random.nextInt(5, 20)
                    "$smallNum1 × $smallNum2" to (smallNum1 * smallNum2)
                }
                else -> "$num1 + $num2" to (num1 + num2)
            }
            
            return MathChallenge(question, answer)
        }
    }
}
