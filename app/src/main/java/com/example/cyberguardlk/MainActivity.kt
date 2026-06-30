package com.example.cyberguardlk

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.telephony.SmsManager
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import com.google.firebase.database.*
import com.example.cyberguardlk.R

class MainActivity : AppCompatActivity() {

    private lateinit var tvPost: TextView
    private lateinit var tvScore: TextView
    private lateinit var tvLogs: TextView

    // 💡 ඔයාට SMS එක ගෙන්න ගන්න අවශ්‍ය අලුත්ම අංකය
    private var adminPhoneNumber: String = "0761836052"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvPost = findViewById(R.id.tvLatestPost)
        tvScore = findViewById(R.id.tvLatestScore)
        tvLogs = findViewById(R.id.tvLogs)

        // Runtime Device Permissions Request for Native SIM SMS sending
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.SEND_SMS), 1)
        }

        // ලොග්ස් ටික මුල ඉඳන් පිරිසිදුව පෙන්වීම
        tvLogs.text = "[SYSTEM INIT] Mobile Monitoring Terminal Active.\n"
        tvLogs.append("[INIT] Registered Phone Target Hooked: $adminPhoneNumber\n")

        fetchAdminProfileAndListenFBStream()
        listenToPythonAIAlerts() // 🌟 [NEW] පයිතන් AI එකෙන් එන ඇලර්ට්ස් වලට සවන්දීම ආරම්භ කිරීම
    }

    private fun fetchAdminProfileAndListenFBStream() {
        val dbRef = FirebaseDatabase.getInstance().getReference()

        // Firebase එකේ LiveFBStream node එකට සවන්දීම
        dbRef.child("LiveFBStream").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    tvLogs.append("[SCAN] LiveFBStream node is empty or missing in Firebase.\n")
                    return
                }

                val postText = snapshot.child("post_text").value.toString()
                val score = snapshot.child("severity_score").value.toString().toDoubleOrNull() ?: 1.0
                val classification = snapshot.child("review").value.toString()

                // UI එක සැනෙකින් අප්ඩේට් කිරීම
                tvPost.text = postText
                tvScore.text = "AI Risk Score: $score / 10"
                tvLogs.append("[STREAM INGESTION] New Facebook Activity Received. Analyzing Threat Vectors...\n")

                // අවදානම 7.5 ට වඩා වැඩි නම් සිම් එක හරහා සැබෑ SMS එකක් පිටත් කිරීම
                if (score > 7.5) {
                    triggerNativeSIMSMS(postText, score, classification)
                } else {
                    tvLogs.append("[SCAN RESULT] Content categorized as Safe.\n")
                }
            }
            override fun onCancelled(error: DatabaseError) {
                tvLogs.append("❌ Stream Database Error: ${error.message}\n")
            }
        })
    }

    // 🌟 [NEW FUNCTION]: පයිතන් කේතයෙන් Firebase එකේ 'alerts' වලට දාන ඩේටා ඇප් එකට ලයිව් ලබාගැනීම
    private fun listenToPythonAIAlerts() {
        val dbRef = FirebaseDatabase.getInstance().getReference("alerts")

        dbRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                // අන්තිමටම එකතු වුණු ඇලර්ට් එක පමණක් ලබා ගැනීම
                val lastAlert = snapshot.children.lastOrNull()

                if (lastAlert != null) {
                    val threatType = lastAlert.child("threat_type").value.toString()
                    val content = lastAlert.child("content").value.toString()

                    // ඇප් එකේ Logs ටැබ් එකට ලයිව් අප්ඩේට් එක දමමු
                    tvLogs.append("🚨 [AI THREAT INGESTED]: Type: $threatType | Triggering App Pop-up...\n")

                    // 📲 ඇප් එක ඇතුළේ ලස්සන Alert Pop-up එකක් පෙන්වීම
                    showCyberGuardAlert(threatType, content)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                tvLogs.append("❌ AI Alerts Database Error: ${error.message}\n")
            }
        })
    }

    // 🌟 [NEW FUNCTION]: ෆෝන් එක ඇතුළේ Alert Dialog Pop-up එක පෙන්වන කොටස
    private fun showCyberGuardAlert(threatType: String, content: String) {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("🚨 CyberGuard Threat Detected!")
        builder.setMessage("Classification: $threatType\n\nContent: \"$content\"")
        builder.setCancelable(false) // පරිශීලකයා බලෙන්ම Dismiss බොත්තම ඔබන තෙක් Pop-up එක මැකී නොයයි
        builder.setPositiveButton("Dismiss and Check") { dialog, _ ->
            dialog.dismiss()
            tvLogs.append("[USER ACTION] Threat acknowledged by Admin.\n")
        }

        // ඇප් එක Background එකේ තිබුණත් Crash නොවී පෙන්වීමට වලංගුභාවය පරීක්ෂා කිරීම
        if (!isFinishing) {
            val alertDialog = builder.create()
            alertDialog.show()
        }
    }

    private fun triggerNativeSIMSMS(post: String, score: Double, review: String) {
        try {
            val smsManager: SmsManager = SmsManager.getDefault()

            val msgBody = """
                [CyberGuard SL Live Threat Alert]
                සමාජ මාධ්‍ය අවදානමක් හඳුනාගන්නා ලදී!
                -----------------------------------
                පෝස්ට්: "${post.take(45)}..."
                Risk Score: $score / 10
                AI Review: $review
                -----------------------------------
                SL Police Cyber Crimes Division.
            """.trimIndent()

            val parts = smsManager.divideMessage(msgBody)
            smsManager.sendMultipartTextMessage(adminPhoneNumber, null, parts, null, null)

            tvLogs.append("🚨 [CRITICAL ALERT DETECTED] Native Device SMS Dispatched to $adminPhoneNumber\n")
        } catch (e: Exception) {
            tvLogs.append("❌ SMS Ingestion Dispatch Failure: ${e.message}\n")
        }
    }
}