package com.example.services

import android.content.Context
import android.net.Uri
import com.example.models.AegisFullBackup
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

sealed class BackupValidationResult {
    data class Valid(val backup: AegisFullBackup, val summaryText: String) : BackupValidationResult()
    data class Invalid(val errorMessage: String) : BackupValidationResult()
}

object JsonBackupService {
    private val moshi: Moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val backupAdapter = moshi.adapter(AegisFullBackup::class.java).indent("  ")

    fun serializeBackup(backup: AegisFullBackup): String = backupAdapter.toJson(backup)

    fun parseAndValidateBackup(rawJson: String): BackupValidationResult {
        if (rawJson.isBlank()) {
            return BackupValidationResult.Invalid("Selected file is empty.")
        }
        return try {
            val parsed = backupAdapter.fromJson(rawJson)
                ?: return BackupValidationResult.Invalid("File does not contain valid Aegis FIRE backup JSON.")
            if (parsed.schemaVersion <= 0) {
                return BackupValidationResult.Invalid("Unsupported backup schema version.")
            }
            if (parsed.fireParameters.currentAge < 18 || parsed.fireParameters.targetAge <= parsed.fireParameters.currentAge) {
                return BackupValidationResult.Invalid("Backup contains invalid FIRE age parameters.")
            }
            val summary = buildString {
                append("${parsed.holdings.size} holdings")
                append(", ${parsed.debtAccounts.size} debts")
                append(", ${parsed.recurringTransactions.size} cashflow rules")
                append(", ${parsed.budgetCategories.size} budgets")
                append(", ${parsed.savedProfiles.size} saved scenarios")
            }
            BackupValidationResult.Valid(parsed, summary)
        } catch (e: Exception) {
            BackupValidationResult.Invalid("Unable to parse JSON backup: ${e.message ?: "Malformed JSON"}")
        }
    }

    fun writeBackupToUri(context: Context, uri: Uri, jsonContent: String): Boolean = try {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(jsonContent.toByteArray(Charsets.UTF_8))
            stream.flush()
            true
        } ?: false
    } catch (_: Exception) {
        false
    }

    fun readBackupFromUri(context: Context, uri: Uri): String? = try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader(Charsets.UTF_8).readText()
        }
    } catch (_: Exception) {
        null
    }
}
