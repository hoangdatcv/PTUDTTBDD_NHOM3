package com.example.btl_android.chat

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.btl_android.R
import kotlinx.coroutines.launch

class HealthChatFragment : Fragment(R.layout.fragment_health_chat) {
    private val viewModel: ChatViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val conversation = view.findViewById<ScrollView>(R.id.chat_conversation)
        val transcript = view.findViewById<LinearLayout>(R.id.chat_transcript)
        val disconnected = view.findViewById<TextView>(R.id.chat_disconnected)
        val input = view.findViewById<EditText>(R.id.chat_input)
        val send = view.findViewById<View>(R.id.chat_send)

        fun sendMessage(): Boolean {
            val sent = viewModel.send(input.text.toString())
            if (sent) input.text.clear()
            return sent
        }

        send.isEnabled = input.text.isNotBlank()
        input.doAfterTextChanged { send.isEnabled = !it.isNullOrBlank() }
        send.setOnClickListener { sendMessage() }
        input.setOnEditorActionListener { _, actionId, _ ->
            actionId == EditorInfo.IME_ACTION_SEND && sendMessage()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.messages.collect { messages ->
                    for (message in messages.drop(transcript.childCount)) {
                        val bubble = layoutInflater.inflate(R.layout.item_chat_message, transcript, false) as TextView
                        bubble.text = message
                        transcript.addView(bubble)
                    }
                    disconnected.isVisible = messages.isNotEmpty()
                    if (messages.isNotEmpty()) {
                        conversation.post {
                            val content = conversation.getChildAt(0)
                            conversation.smoothScrollTo(0, (content.height - conversation.height).coerceAtLeast(0))
                        }
                    }
                }
            }
        }
    }
}
