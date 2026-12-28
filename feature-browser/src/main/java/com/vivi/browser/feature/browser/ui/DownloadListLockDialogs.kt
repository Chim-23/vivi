package com.vivi.browser.feature.browser.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.vivi.browser.data.prefs.DownloadListPasswordLock

@Composable
fun DownloadListUnlockDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    onForgotPassword: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    PasswordLockDialogCard(
        title = "输入密码",
        subtitle = "下载列表已开启密码保护",
        onDismiss = onDismiss,
        confirmLabel = "解锁",
        onConfirm = { onConfirm(password) },
        extraActions = {
            TextButton(onClick = onForgotPassword, modifier = Modifier.fillMaxWidth()) {
                Text("忘记密码？通过密保重置")
            }
        },
    ) {
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("密码") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
        )
    }
}

@Composable
fun DownloadListLockSetupDialog(
    onDismiss: () -> Unit,
    onConfirm: (password: String, confirm: String, questionId: String, answer: String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var questionExpanded by remember { mutableStateOf(false) }
    var questionId by remember { mutableStateOf(DownloadListPasswordLock.securityQuestions.first().first) }
    val questionLabel = DownloadListPasswordLock.questionLabel(questionId)

    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(16.dp)) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("设置下载列表密码", style = MaterialTheme.typography.titleLarge)
                Text(
                    "请设置密码与密保问题，用于打开下载列表及忘记密码时重置。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("确认密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
                Text("密保问题", style = MaterialTheme.typography.labelLarge)
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { questionExpanded = !questionExpanded },
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            questionLabel,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            if (questionExpanded) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown,
                            contentDescription = null,
                        )
                    }
                    DropdownMenu(
                        expanded = questionExpanded,
                        onDismissRequest = { questionExpanded = false },
                    ) {
                        DownloadListPasswordLock.securityQuestions.forEach { (id, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    questionId = id
                                    questionExpanded = false
                                },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = answer,
                    onValueChange = { answer = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("密保答案") },
                    singleLine = true,
                )
                DialogCancelConfirmRow(
                    onCancel = onDismiss,
                    confirmLabel = "开启密码保护",
                    onConfirm = { onConfirm(password, confirm, questionId, answer) },
                )
            }
        }
    }
}

@Composable
fun DownloadListLockResetDialog(
    questionLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (answer: String, newPassword: String, confirmPassword: String) -> Unit,
) {
    var answer by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }

    PasswordLockDialogCard(
        title = "重置密码",
        subtitle = questionLabel,
        onDismiss = onDismiss,
        confirmLabel = "重置并解锁",
        onConfirm = { onConfirm(answer, newPassword, confirm) },
    ) {
        OutlinedTextField(
            value = answer,
            onValueChange = { answer = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("密保答案") },
            singleLine = true,
        )
        OutlinedTextField(
            value = newPassword,
            onValueChange = { newPassword = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("新密码") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
        )
        OutlinedTextField(
            value = confirm,
            onValueChange = { confirm = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("确认新密码") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
        )
    }
}

@Composable
fun DownloadListDisableLockDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    PasswordLockDialogCard(
        title = "关闭密码保护",
        subtitle = "请输入当前密码以关闭下载列表密码",
        onDismiss = onDismiss,
        confirmLabel = "关闭",
        onConfirm = { onConfirm(password) },
    ) {
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("密码") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
        )
    }
}

@Composable
private fun PasswordLockDialogCard(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    extraActions: (@Composable () -> Unit)? = null,
    fields: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(shape = RoundedCornerShape(16.dp)) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                fields()
                extraActions?.invoke()
                DialogCancelConfirmRow(
                    onCancel = onDismiss,
                    confirmLabel = confirmLabel,
                    onConfirm = onConfirm,
                )
            }
        }
    }
}

@Composable
private fun DialogCancelConfirmRow(
    onCancel: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onCancel) {
            Text("取消")
        }
        TextButton(onClick = onConfirm) {
            Text(confirmLabel)
        }
    }
}