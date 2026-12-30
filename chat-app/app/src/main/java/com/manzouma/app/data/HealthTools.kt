package com.manzouma.app.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/**
 * What the phone itself knows about his body: the step counter it already carries.
 *
 * This is the honest half of the health item. Steps come from the phone's own sensor with no
 * account and no permission beyond the activity recognition the sensor needs. Sleep, heart rate
 * and workouts are not on this phone's sensors — those come from Google Fit or Health Connect,
 * which is a connector he links himself, and the app says exactly that instead of guessing a
 * number.
 */
object HealthTools {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "health_steps", "خطوات النهاردة",
            "بيقرا عدد الخطوات من حساس الموبايل نفسه، من غير أي حساب",
            ToolKind.PHONE, "health_steps", emptyList(), returns = "text"
        ),
        ToolSpec(
            "health_note", "الصحة غير الخطوات",
            "بيقول بوضوح إن النوم ونبض القلب والتمارين محتاجة ربط Google Fit أو Health Connect",
            ToolKind.PHONE, "health_note", emptyList(), returns = "text"
        )
    )

    /** Reads the step counter once. Returns the line he reads. */
    private fun steps(context: Context): String {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            ?: return "الموبايل ده مفيهوش حساس خطوات."
        val sensor = manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            ?: return "الموبايل ده مفيهوش عدّاد خطوات."
        val box = arrayOfNulls<Float>(1)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event != null && event.values.isNotEmpty()) box[0] = event.values[0]
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_FASTEST)
        Thread.sleep(700)
        manager.unregisterListener(listener)
        val value = box[0]
            ?: return "الحساس ما رجّعش قراءة — جرّب تاني بعد شوية."
        return "من آخر مرة الموبايل فتح: " + value.toInt() + " خطوة (العدّاد من بداية التشغيل)."
    }

    fun run(target: String, values: Map<String, String>): BiText {
        val context = appContext ?: return BiText("محتاج سياق التطبيق.", "I need the app context.")
        return when (target) {
            "health_steps" -> {
                val line = steps(context)
                BiText(line, line)
            }
            "health_note" -> {
                val line = "الخطوات بقراها من حساس الموبايل. النوم ونبض القلب والتمارين مش على حساسات الموبايل — " +
                    "دي بتيجي من Google Fit أو Health Connect، وربطها بيدك إنت من صفحة الاتصالات."
                BiText(line, line)
            }
            else -> BiText("أداة صحة مش معروفة: $target", "Unknown health tool: $target")
        }
    }
}
