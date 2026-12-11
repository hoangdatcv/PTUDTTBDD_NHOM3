package com.example.btl_android.reminders

import android.Manifest
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.DialogInterface
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.btl_android.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

internal class ReminderPermission(
    private val fragment: Fragment,
    private val onResult: (Boolean) -> Unit,
) {
    private val permission = Manifest.permission.POST_NOTIFICATIONS
    private val launcher = fragment.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted && !fragment.shouldShowRequestPermissionRationale(permission)) showSettingsAction()
        onResult(granted)
    }

    init {
        fragment.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                fragment.childFragmentManager.setFragmentResultListener(RATIONALE_RESULT, owner) { _, result ->
                    if (result.getBoolean(CONTINUE)) launcher.launch(permission) else onResult(false)
                }
            }
        })
    }

    fun request() {
        when {
            !ReminderScheduler.needsNotificationPermission(fragment.requireContext()) -> onResult(true)
            fragment.shouldShowRequestPermissionRationale(permission) ->
                ReminderPermissionRationale().show(fragment.childFragmentManager, RATIONALE_RESULT)
            else -> launcher.launch(permission)
        }
    }

    private fun showSettingsAction() {
        val activity = fragment.requireActivity()
        Snackbar.make(activity.findViewById(R.id.main), "Bật quyền thông báo để nhận nhắc lịch.", Snackbar.LENGTH_LONG)
            .setAction("Cài đặt") {
                try {
                    activity.startActivity(Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", activity.packageName, null)
                    ))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(activity, "Hãy mở cài đặt thông báo của ứng dụng.", Toast.LENGTH_SHORT).show()
                }
            }.show()
    }
}

class ReminderPermissionRationale : DialogFragment() {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog =
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Cho phép thông báo")
            .setMessage("Ứng dụng dùng thông báo để nhắc bạn uống thuốc và đi khám theo lịch đã lưu.")
            .setPositiveButton("Tiếp tục") { _, _ -> respond(true) }
            .setNegativeButton("Để sau") { _, _ -> respond(false) }
            .create()

    override fun onCancel(dialog: DialogInterface) {
        super.onCancel(dialog)
        respond(false)
    }

    private fun respond(continueRequest: Boolean) {
        val result = Bundle().apply { putBoolean(CONTINUE, continueRequest) }
        parentFragmentManager.setFragmentResult(RATIONALE_RESULT, result)
    }
}

private const val RATIONALE_RESULT = "reminder_permission_rationale"
private const val CONTINUE = "continue_permission_request"
