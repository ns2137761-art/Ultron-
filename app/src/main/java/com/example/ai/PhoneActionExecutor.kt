package com.example.ai

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

data class ExecutionOutcome(
    val success: Boolean,
    val message: String
)

class PhoneActionExecutor(private val context: Context) {

    fun execute(action: JarvisActionResult): ExecutionOutcome {
        return when (action.action) {
            ActionType.NONE, ActionType.SPEAK_TIME -> ExecutionOutcome(true, "Completed")
            ActionType.CALL -> placeCall(action.target)
            ActionType.SMS -> sendSms(action.target, action.extra)
            ActionType.OPEN_APP -> openInstalledApp(action.target)
            ActionType.SET_ALARM -> setAlarm(action.target, action.extra)
            ActionType.SET_TIMER -> setTimer(action.target, action.extra)
            ActionType.FLASHLIGHT -> toggleFlashlight(action.target.equals("ON", ignoreCase = true))
            ActionType.NAVIGATE -> navigateTo(action.target)
            ActionType.WEB_SEARCH, ActionType.WEATHER -> searchWeb(action.target)
            ActionType.EMERGENCY -> executeEmergency(action.target, action.extra)
            ActionType.REMEMBER, ActionType.FORGET, ActionType.RENAME_ASSISTANT -> {
                ExecutionOutcome(true, "Handled by repository")
            }
        }
    }

    private fun placeCall(target: String): ExecutionOutcome {
        val number = resolvePhoneNumber(target)
        if (number.isNullOrBlank()) {
            return ExecutionOutcome(false, "Could not find a phone number for \"$target\".")
        }
        val canDirectCall = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val intentAction = if (canDirectCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(intentAction, Uri.parse("tel:${Uri.encode(number)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntentSafely(intent, if (canDirectCall) "Calling $target ($number)" else "Opened dialer for $target")
    }

    private fun sendSms(target: String, body: String): ExecutionOutcome {
        val number = resolvePhoneNumber(target)
        val smsUri = Uri.parse("smsto:${Uri.encode(number ?: target)}")
        val canDirectSms = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED

        if (canDirectSms && !number.isNullOrBlank() && body.isNotBlank()) {
            return try {
                val smsManager = context.getSystemService(SmsManager::class.java)
                smsManager?.sendTextMessage(number, null, body, null, null)
                ExecutionOutcome(true, "SMS sent to $target ($number)")
            } catch (_: Exception) {
                openSmsComposer(smsUri, body, target)
            }
        }
        return openSmsComposer(smsUri, body, target)
    }

    private fun openSmsComposer(smsUri: Uri, body: String, target: String): ExecutionOutcome {
        val intent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
            if (body.isNotBlank()) putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntentSafely(intent, "Opened SMS composer for $target")
    }

    private fun openInstalledApp(appName: String): ExecutionOutcome {
        val query = appName.trim().lowercase()
        if (query.isEmpty()) return ExecutionOutcome(false, "No app name provided.")

        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(launcherIntent, 0)
        val matched = apps.firstOrNull { resolveInfo ->
            val label = resolveInfo.loadLabel(pm).toString().lowercase()
            label == query || label.contains(query) || resolveInfo.activityInfo.packageName.lowercase().contains(query)
        }

        if (matched != null) {
            val launch = pm.getLaunchIntentForPackage(matched.activityInfo.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launch != null) {
                return launchIntentSafely(launch, "Opened ${matched.loadLabel(pm)}")
            }
        }
        return ExecutionOutcome(false, "App \"$appName\" is not installed on this device.")
    }

    private fun setAlarm(timeHhMm: String, label: String): ExecutionOutcome {
        val parts = timeHhMm.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 7
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Jarvis Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntentSafely(intent, "Alarm set for $timeHhMm")
    }

    private fun setTimer(secondsText: String, label: String): ExecutionOutcome {
        val seconds = secondsText.toIntOrNull()?.coerceAtLeast(1) ?: 300
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Jarvis Timer" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntentSafely(intent, "Timer started ($seconds s)")
    }

    private fun toggleFlashlight(turnOn: Boolean): ExecutionOutcome {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return ExecutionOutcome(false, "No camera flash hardware found on this device.")
            cameraManager.setTorchMode(cameraId, turnOn)
            ExecutionOutcome(true, if (turnOn) "Flashlight turned ON" else "Flashlight turned OFF")
        } catch (e: Exception) {
            ExecutionOutcome(false, "Unable to toggle flashlight: ${e.localizedMessage}")
        }
    }

    private fun navigateTo(destination: String): ExecutionOutcome {
        val navIntent = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${Uri.encode(destination)}")).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val mapsAttempt = launchIntentSafely(navIntent, "Navigating to $destination")
        if (mapsAttempt.success) return mapsAttempt

        val geoFallback = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(destination)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntentSafely(geoFallback, "Opened map search for $destination")
    }

    private fun searchWeb(query: String): ExecutionOutcome {
        val url = "https://www.google.com/search?q=${Uri.encode(query)}"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchIntentSafely(intent, "Opened web search for \"$query\"")
    }

    private fun executeEmergency(contact: String, message: String): ExecutionOutcome {
        if (contact.isBlank()) {
            return ExecutionOutcome(false, "No emergency contact saved yet. Add one in Settings.")
        }
        sendSms(contact, message)
        return placeCall(contact)
    }

    private fun resolvePhoneNumber(input: String): String? {
        val cleaned = input.trim()
        val digitsOnly = cleaned.replace(Regex("[^0-9+]"), "")
        if (digitsOnly.length >= 3 && digitsOnly.count { it.isDigit() } >= 3 && cleaned.all { it.isDigit() || it in "+- ()" }) {
            return digitsOnly
        }

        val hasContactsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasContactsPerm) return null

        return try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$cleaned%"),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(1)?.trim()
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun launchIntentSafely(intent: Intent, successMessage: String): ExecutionOutcome {
        return try {
            context.startActivity(intent)
            ExecutionOutcome(true, successMessage)
        } catch (_: Exception) {
            ExecutionOutcome(false, "No app available on this device to handle this action.")
        }
    }
}
