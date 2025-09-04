package com.example.focuspause.ui.activities

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.focuspause.data.MathChallenge
import com.example.focuspause.data.UserPreferences
import com.example.focuspause.data.dataStore
import com.example.focuspause.ui.theme.FocusPauseTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BlockingOverlayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        val blockedPackage = intent.getStringExtra("blocked_package") ?: ""
        Log.e("FocusPauseBlocking", "BlockingOverlayActivity created for package: $blockedPackage")
        
        setContent {
            FocusPauseTheme {
                BlockingOverlay(
                    blockedPackage = blockedPackage,
                    onTimerComplete = { finish() },
                    onChallengeComplete = { finish() }
                )
            }
        }
    }
}

@Composable
fun BlockingOverlay(
    blockedPackage: String,
    onTimerComplete: () -> Unit,
    onChallengeComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val userPreferences = remember { UserPreferences(context.dataStore) }
    val scope = rememberCoroutineScope()
    
    val pauseDuration by userPreferences.pauseDuration.collectAsStateWithLifecycle(initialValue = 15)
    
    var timeRemaining by remember { mutableStateOf(0L) }
    var totalTime by remember { mutableStateOf(0L) }
    var showChallenge by remember { mutableStateOf(false) }
    var currentChallenge by remember { mutableStateOf<MathChallenge?>(null) }
    var userAnswer by remember { mutableStateOf("") }
    var challengeResult by remember { mutableStateOf<String?>(null) }
    var appName by remember { mutableStateOf("") }
    
    // Initialize timer and get app name
    LaunchedEffect(pauseDuration, blockedPackage) {
        val duration = pauseDuration * 60 * 1000L // Convert minutes to milliseconds
        timeRemaining = duration
        totalTime = duration
        
        // Get app name
        try {
            val packageManager = context.packageManager
            val appInfo = packageManager.getApplicationInfo(blockedPackage, 0)
            appName = packageManager.getApplicationLabel(appInfo).toString()
        } catch (e: Exception) {
            appName = "App"
        }
    }
    
    // Countdown timer
    LaunchedEffect(timeRemaining, showChallenge) {
        while (timeRemaining > 0 && !showChallenge) {
            delay(1000L)
            timeRemaining -= 1000L
        }
        if (timeRemaining <= 0) {
            onTimerComplete()
        }
    }
    
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (!showChallenge) {
                // Timer display
                Text(
                    text = "$appName Blocked",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                Text(
                    text = "This app is currently blocked. Take a break!",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
                
                Spacer(modifier = Modifier.height(24.dp))
                
                // Progress indicator
                val progress = if (totalTime > 0) {
                    (totalTime - timeRemaining).toFloat() / totalTime.toFloat()
                } else 0f
                
                CircularProgressIndicator(
                    progress = progress,
                    modifier = Modifier.size(120.dp),
                    strokeWidth = 8.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                
                Spacer(modifier = Modifier.height(32.dp))
                
                // Countdown display
                Card(
                    modifier = Modifier.size(200.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = formatTime(timeRemaining),
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(32.dp))
                
                Button(
                    onClick = {
                        currentChallenge = MathChallenge.generate()
                        showChallenge = true
                        userAnswer = ""
                        challengeResult = null
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("I'm Ready", fontSize = 18.sp)
                }
                
            } else {
                // Math challenge display
                currentChallenge?.let { challenge ->
                    Text(
                        text = "Solve this to continue:",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Text(
                            text = challenge.question,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    OutlinedTextField(
                        value = userAnswer,
                        onValueChange = { userAnswer = it },
                        label = { Text("Your Answer") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    challengeResult?.let { result ->
                        Text(
                            text = result,
                            color = if (result.contains("Correct")) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                showChallenge = false
                                currentChallenge = null
                                userAnswer = ""
                                challengeResult = null
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }
                        
                        Button(
                            onClick = {
                                val answer = userAnswer.toIntOrNull()
                                if (answer == challenge.correctAnswer) {
                                    challengeResult = "Correct! You can continue."
                                    scope.launch {
                                        delay(1500)
                                        onChallengeComplete()
                                    }
                                } else {
                                    challengeResult = "Wrong answer. Try again or wait for the timer."
                                    scope.launch {
                                        delay(2000)
                                        challengeResult = null
                                        userAnswer = ""
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Submit")
                        }
                    }
                }
            }
        }
    }
}

private fun formatTime(milliseconds: Long): String {
    val totalSeconds = milliseconds / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%02d:%02d", minutes, seconds)
}
