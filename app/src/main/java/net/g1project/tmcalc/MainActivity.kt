package net.g1project.tmcalc

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Toast
import android.widget.Button
import android.widget.Switch
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TableLayout
import android.widget.TableRow
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var overlayBtn: Button
    private lateinit var a11yBtn: Button
    /** 접근성이 켜져 있을 때만 보이는 작은 글자 링크: 접근성 설정 열기 (업데이트 후 껐다 켜기용) */
    private lateinit var a11yLink: TextView
    private lateinit var startBtn: Button
    private lateinit var modeCalc: TextView
    private lateinit var modeOpt: TextView
    private lateinit var labLine: LinearLayout
    private lateinit var labText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 예전 버전의 성장 기록 파일 정리 (기능 없앰)
        runCatching { java.io.File(filesDir, "growth.json").delete() }
        val dp = resources.displayMetrics.density
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * dp).toInt(), (32 * dp).toInt(), (24 * dp).toInt(), (24 * dp).toInt())
        }
        root.addView(TextView(this).apply {
            text = "테이밍마스터2 성장률 계산 레이어"
            textSize = 20f
            setTextColor(Color.WHITE)
        })
        root.addView(TextView(this).apply {
            text = "\n게임에서 소환수 정보 화면을 띄운 뒤 떠 있는 '계산' 버튼을 누르면 " +
                "화면을 읽어 총 성장률(계산기 기준)과 총 능력치 점수를 보여줍니다. " +
                "'자세히'를 열면 강화별(최대 +5강) 수치와 등급도 볼 수 있습니다.\n\n" +
                "· 끌 때는 '계산' 버튼을 꾹 눌러 아래에 나오는 쓰레기통에 끌어다 놓거나, 이 화면의 '레이어 끄기'를 누르세요.\n" +
                "· 버튼은 끌어서 옮길 수 있습니다.\n" +
                "· 잘못 읽힌 값은 결과창에서 직접 고치면 바로 다시 계산됩니다.\n" +
                "· 화면은 '계산'을 누를 때만 한 장 찍습니다 (계속 화면 공유하지 않아 게임이 느려지지 않음).\n" +
                "· 찍은 화면은 폰 안에서만 처리되며 어디에도 전송되지 않습니다.\n" +
                "· 아래에서 [최적화]를 고르면 버튼이 '최적화'가 됩니다. 룬 비교 화면에서 누르면 바꾸면 몇 %인지, 그 밖의 화면에서 누르면 내 스펙 입력 창이 뜹니다.\n"
            textSize = 14f
        })
        status = TextView(this).apply { textSize = 14f; setPadding(0, 0, 0, (16 * dp).toInt()) }
        root.addView(status)
        overlayBtn = Button(this).apply {
            text = "1. 다른 앱 위에 표시 권한 허용"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        }
        // 버튼 사이 간격
        fun spaced() = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (10 * dp).toInt() }
        // 도움말 ? (제목 줄 오른쪽)
        fun helpRow(label: String, title: String, body: String) = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, (18 * dp).toInt(), 0, (6 * dp).toInt())
            addView(TextView(this@MainActivity).apply { text = label; textSize = 13f; setTextColor(Color.parseColor("#9A9DA3")) }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(TextView(this@MainActivity).apply {
                text = "?"; textSize = 13f; gravity = Gravity.CENTER; setTextColor(Color.parseColor("#80CBC4")); typeface = android.graphics.Typeface.DEFAULT_BOLD
                background = android.graphics.drawable.GradientDrawable().apply { shape = android.graphics.drawable.GradientDrawable.OVAL; setStroke((2 * dp).toInt(), Color.parseColor("#80CBC4")) }
                setOnClickListener { AlertDialog.Builder(this@MainActivity).setTitle(title).setMessage(body).setPositiveButton("확인", null).show() }
            }, LinearLayout.LayoutParams((26 * dp).toInt(), (26 * dp).toInt()))
        }
        root.addView(helpRow("권한", "권한", "· 다른 앱 위에 표시 : 꼭 켜야 해요. 게임 위에 버튼·창을 띄워요\n· 접근성 화면 캡처 : 꼭 켜야 해요. 버튼을 누를 때 게임 화면 글자를 읽어요 (누를 때만, 폰 밖으로 안 보냄)\n\n켜져 있으면 ✓ 표시.\n\n업데이트 후 접근성 껐다 켜기 (선택 · 안드로이드 14 이상)\n· 같은 접근성이에요. 이미 켜 둔 폰은 한 번 껐다 켜면 게임 창만 골라 찍는 기능이 적용돼요 (✓ 버튼 아래 노란 글자가 보이면 아직 안 된 것, 눌러서 설정으로)\n· 안 해도 다 동작해요 (찍을 때 버튼·창을 잠깐 숨김)\n· 하면 좋은 점: 화면이 안 깜빡임, 창이 게임을 가려도 읽힘, 룬 비교 [자동]·전투 측정이 부드러움"))
        root.addView(overlayBtn, spaced())
        a11yBtn = Button(this).apply {
            text = "2. 접근성에서 화면 캡처 켜기"
            setOnClickListener { openA11ySettings() }
        }
        root.addView(a11yBtn, spaced())
        a11yLink = TextView(this).apply {
            textSize = 13f; gravity = Gravity.END; setPadding(0, (6 * dp).toInt(), (4 * dp).toInt(), 0)
            setOnClickListener { openA11yReenable() }
        }
        root.addView(a11yLink)
        root.addView(helpRow("게임 위 버튼", "게임 위 버튼", "· 성장률 계산 : 소환수 정보 화면에서 누르면 성장률·등급 계산\n· 최적화 : 룬 비교 화면에서 누르면 \"바꾸면 +x%\", 그 밖의 화면에서 누르면 내 스펙 입력 창\n\n▶ 최적화를 쓰려면 앱 › 메뉴 › 최적화에서 내 스펙·덱을 먼저 적어 두세요."))
        fun segBtn(label: String, onClick: () -> Unit) = TextView(this).apply {
            text = label
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, (11 * dp).toInt(), 0, (11 * dp).toInt())
            setOnClickListener { onClick() }
        }
        modeCalc = segBtn("성장률 계산") { setMode(false) }
        modeOpt = segBtn("최적화 (스펙 · 룬 비교)") { setMode(true) }
        root.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding((3 * dp).toInt(), (3 * dp).toInt(), (3 * dp).toInt(), (3 * dp).toInt())
            background = android.graphics.drawable.GradientDrawable().apply { setColor(Color.parseColor("#1E1F22")); cornerRadius = 10 * dp }
            addView(modeCalc, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = (3 * dp).toInt() })
            addView(modeOpt, LinearLayout.LayoutParams(0, -2, 1f))
        }, LinearLayout.LayoutParams(-1, -2))
        // 연구실에서 실험을 [시작]했을 때만 보이는 줄
        labText = TextView(this).apply { textSize = 14f; setTextColor(Color.WHITE) }
        labLine = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((12 * dp).toInt(), (8 * dp).toInt(), (8 * dp).toInt(), (8 * dp).toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#1E1F22")); cornerRadius = 10 * dp
                setStroke((1 * dp).toInt(), Color.parseColor("#B39DDB"))
            }
            addView(labText, LinearLayout.LayoutParams(0, -2, 1f))
            addView(Button(this@MainActivity).apply {
                text = "멈추기"
                setOnClickListener {
                    AppPrefs.setLabActive(this@MainActivity, null)
                    Toast.makeText(this@MainActivity, "실험을 멈췄어요.", Toast.LENGTH_SHORT).show()
                    refresh()
                }
            })
        }
        root.addView(labLine, LinearLayout.LayoutParams(-1, -2).apply { topMargin = (8 * dp).toInt() })
        startBtn = Button(this).apply {
            text = "3. 레이어 시작"
            setOnClickListener { startOverlay() }
        }
        root.addView(startBtn, spaced())
        // 최적화 · 소환수 · 설정은 버튼 하나(메뉴)로 모은다
        root.addView(Button(this).apply {
            text = "메뉴"
            setOnClickListener { openMenu() }
        }, spaced())
        root.addView(Button(this).apply {
            text = "레이어 끄기"
            setOnClickListener {
                stopService(Intent(this@MainActivity, OverlayService::class.java))
                // 서비스 onDestroy 가 끝난 뒤에 상태 문구를 갱신한다
                postDelayed({ refresh() }, 400)
            }
        }, spaced())
        // 오른쪽 아래 버전
        root.addView(TextView(this).apply {
            text = "v" + runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()
            textSize = 12f
            setTextColor(Color.parseColor("#8A8D93"))
            gravity = Gravity.END
            setPadding(0, (16 * dp).toInt(), 0, 0)
        }, LinearLayout.LayoutParams(-1, -2))
        root.gravity = Gravity.TOP

        // Android 15부터는 앱이 상태바 뒤까지 그려진다(edge-to-edge). 모든 버전에서 똑같이 동작하도록
        // 직접 edge-to-edge 로 두고, 상태바/내비게이션바 높이만큼 여백을 준다 (제목이 가려지지 않게).
        val scroll = ScrollView(this).apply { addView(root) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            val base = intArrayOf(root.paddingLeft, root.paddingTop, root.paddingRight, root.paddingBottom)
            scroll.setOnApplyWindowInsetsListener { _, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                root.setPadding(base[0] + bars.left, base[1] + bars.top, base[2] + bars.right, base[3] + bars.bottom)
                insets
            }
        }
        setContentView(scroll)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2)
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val canOverlay = Settings.canDrawOverlays(this)
        val canShot = ScreenshotService.instance != null
        overlayBtn.isEnabled = !canOverlay
        // 켜져 있으면 버튼은 ✓ 완료 모양(못 누름), 설정은 아래 작은 글자 링크로
        a11yBtn.isEnabled = !canShot
        val winOk = ScreenshotService.windowCapable()
        a11yLink.visibility = if (canShot) View.VISIBLE else View.GONE
        if (winOk == false) { a11yLink.text = "깜빡임 없애기 (선택): 접근성 껐다 켜기 ›"; a11yLink.setTextColor(Color.parseColor("#F2B84B")) }
        else { a11yLink.text = "접근성 설정 열기 ›"; a11yLink.setTextColor(Color.parseColor("#9A9DA3")) }
        startBtn.isEnabled = canOverlay && canShot
        overlayBtn.text = if (canOverlay) "✓ 다른 앱 위에 표시 권한 켜짐" else "1. 다른 앱 위에 표시 권한 허용"
        a11yBtn.text = when {
            !canShot -> "2. 접근성에서 화면 캡처 켜기"
            else -> "✓ 접근성 화면 캡처 켜짐"
        }
        // 버튼 모드: 연구 중이면 고르기는 흐리게, 연구 줄을 보임
        val lab = AppPrefs.labActive(this)
        val opt = AppPrefs.runeMode(this)
        val dpx = resources.displayMetrics.density
        fun paint(v: TextView, on: Boolean, color: String) {
            v.setTextColor(if (on) Color.parseColor("#1E1F22") else Color.parseColor("#9A9DA3"))
            v.typeface = if (on) android.graphics.Typeface.DEFAULT_BOLD else android.graphics.Typeface.DEFAULT
            v.background = if (on) android.graphics.drawable.GradientDrawable().apply { setColor(Color.parseColor(color)); cornerRadius = 8 * dpx } else null
        }
        paint(modeCalc, !opt, "#F2B84B"); paint(modeOpt, opt, "#80CBC4")
        (modeCalc.parent as View).alpha = if (lab != null) 0.4f else 1f
        labLine.visibility = if (lab != null) View.VISIBLE else View.GONE
        if (lab != null) labText.text = "연구 중 · " + (LabData.session(LabData.load(this), lab)?.optString("name")?.takeIf { it.isNotEmpty() } ?: "실험")
        status.text = when {
            !canOverlay -> "먼저 '다른 앱 위에 표시' 권한을 켜 주세요."
            !canShot -> "접근성 설정의 '설치된 앱'에서 '${getString(R.string.app_name)}'을(를) 켜 주세요."
            OverlayService.running -> "레이어 실행 중입니다. 게임으로 돌아가세요."
            else -> "준비 완료. 시작을 누르고 게임으로 돌아가세요."
        }
    }

    /**
     * 직접 설치한(APK) 앱은 Android 13부터 접근성이 '제한된 설정'으로 막혀 회색으로 보인다.
     * 그럴 때 푸는 방법을 먼저 알려주고 접근성 설정을 연다.
     */
    private fun openA11ySettings() {
        AlertDialog.Builder(this)
            .setTitle("접근성에서 켜기")
            .setMessage("접근성 → 설치된 앱 → '${getString(R.string.app_name)}' 을 켜 주세요.\n\n" +
                "회색으로 눌리지 않거나 '제한된 설정' 창이 뜨면:\n" +
                "앱 정보 화면 오른쪽 위 ⋮ → '제한된 설정 허용'을 누른 뒤 다시 켜면 됩니다.")
            .setPositiveButton("접근성 설정 열기") { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNeutralButton("앱 정보 열기") { _, _ ->
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
            .show()
    }

    /** 이미 켜져 있을 때: 접근성 설정으로 바로 (업데이트 후 껐다 켜기, 선택) */
    private fun openA11yReenable() {
        val win = ScreenshotService.windowCapable()
        AlertDialog.Builder(this)
            .setTitle("접근성 화면 캡처 (켜짐)")
            .setMessage((if (ScreenshotService.lastWin.isNotEmpty()) "마지막으로 찍은 방식: ${ScreenshotService.lastWin}" + "\n\n" else "") + when (win) {
                true -> "게임 창만 골라 찍기가 적용돼 있어요 (찍을 때 안 깜빡임).\n\n끄면 화면을 못 읽으니 끄지 마세요."
                false -> "지금은 찍을 때 버튼·창을 잠깐 숨기는 방식이에요 (그래도 다 동작해요).\n\n접근성 → 설치된 앱 → '${getString(R.string.app_name)}' 을 한 번 껐다 켜면 게임 창만 골라 찍기가 적용돼서 안 깜빡여요. (선택)"
                else -> "안드로이드 14 미만이라 찍을 때 버튼·창을 잠깐 숨기는 방식이에요 (다 동작해요).\n\n끄면 화면을 못 읽으니 끄지 마세요."
            })
            .setPositiveButton("접근성 설정 열기") { _, _ -> startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            .setNegativeButton("닫기", null)
            .show()
    }

    /** 게임 위 버튼: false = 성장률 계산, true = 최적화 (룬 비교 화면이면 룬 비교, 아니면 내 스펙 입력) */
    private fun setMode(opt: Boolean) {
        if (AppPrefs.labActive(this) != null) {
            Toast.makeText(this, "연구 중에는 버튼이 [연구]예요. [멈추기]를 누르면 고른 모드로 돌아가요.", Toast.LENGTH_SHORT).show()
        }
        AppPrefs.setRuneMode(this, opt)
        refresh()
    }

    private fun openMenu() {
        AlertDialog.Builder(this)
            .setTitle("메뉴")
            .setItems(arrayOf("최적화 · 연구실", "소환수  ›", "설정  ›")) { _, which ->
                when (which) {
                    0 -> openLab()
                    1 -> subMenu("소환수", arrayOf("도감 (보기 / 수정)", "성장률로 추정", "저장 목록 내보내기 / 올리기")) { w ->
                        when (w) { 0 -> startActivity(Intent(this, PetEditorActivity::class.java)); 1 -> openEstimate(); else -> openPresetFiles() }
                    }
                    else -> subMenu("설정", arrayOf("성장증폭 설정", "표시 설정", "만렙 성장률 예측")) { w -> when (w) { 0 -> openSettings(); 1 -> openDisplaySettings(); else -> openPredictSettings() } }
                }
            }
            .show()
    }

    /** 하위 메뉴: [뒤로]로 메뉴로 돌아감 */
    private fun subMenu(title: String, items: Array<String>, onPick: (Int) -> Unit) {
        AlertDialog.Builder(this).setTitle(title)
            .setItems(items) { _, w -> onPick(w) }
            .setNegativeButton("뒤로") { _, _ -> openMenu() }
            .show()
    }

    /** 표시 설정: SS++ 를 넘는 능력치를 계산기 전용 등급 EX(실버)로 보여 줄지 */
    private fun openDisplaySettings() {
        val dp = resources.displayMetrics.density
        // 성장증폭 설정의 스위치와 같은 모양: 파란 스위치 + 글자로 켜짐/꺼짐
        val on = Color.parseColor("#4FC3F7"); val off = Color.parseColor("#8A8D93")
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        val sw = Switch(this).apply {
            textSize = 15f
            setPadding(0, (6 * dp).toInt(), 0, (6 * dp).toInt())
            thumbTintList = ColorStateList(states, intArrayOf(on, Color.parseColor("#D0D2D6")))
            trackTintList = ColorStateList(states, intArrayOf(Color.parseColor("#804FC3F7"), Color.parseColor("#80555960")))
            isChecked = AppPrefs.showSss(this@MainActivity)
            fun paint(checked: Boolean) {
                text = "EX 등급(실버) 표시  " + if (checked) "켜짐" else "꺼짐"
                setTextColor(if (checked) on else off)
            }
            paint(isChecked)
            setOnCheckedChangeListener { _, checked -> paint(checked) }
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * dp).toInt(), (8 * dp).toInt(), (24 * dp).toInt(), 0)
            addView(sw)
            addView(TextView(context).apply {
                text = "\n" + Calculator.BEYOND_HELP
                textSize = 12f
            })
        }
        AlertDialog.Builder(this)
            .setTitle("표시 설정")
            .setView(box)
            .setNegativeButton("취소", null)
            .setPositiveButton("저장") { _, _ -> AppPrefs.setShowSss(this, sw.isChecked) }
            .show()
    }

    /** 연구실: 틀·세션 관리, 기록 보기, 공식 찾기 (세션을 시작하면 레이어 버튼이 [연구]) */
    private fun openLab() = startActivity(Intent(this, LabActivity::class.java))

    /** 만렙 성장률 예측: 계산 결과 맨 아래에 붙일지 (기본 꺼짐) */
    private fun openPredictSettings() {
        val dp = resources.displayMetrics.density
        val on = Color.parseColor("#4FC3F7"); val off = Color.parseColor("#8A8D93")
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        fun makeSwitch(label: String, checked0: Boolean, size: Float, onChange: (Boolean) -> Unit) = Switch(this).apply {
            textSize = size
            setPadding(0, (6 * dp).toInt(), 0, (6 * dp).toInt())
            thumbTintList = ColorStateList(states, intArrayOf(on, Color.parseColor("#D0D2D6")))
            trackTintList = ColorStateList(states, intArrayOf(Color.parseColor("#804FC3F7"), Color.parseColor("#80555960")))
            isChecked = checked0
            fun paint(checked: Boolean) {
                text = label + "  " + if (checked) "켜짐" else "꺼짐"
                setTextColor(if (checked) on else off)
            }
            paint(isChecked)
            setOnCheckedChangeListener { _, checked -> paint(checked); onChange(checked) }
        }
        // 성장 기록(JSON): 예측을 켰을 때만 보임, 켜면 내보내기·저장 목록이 보임
        val logBody = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val logSw = makeSwitch("성장 기록 저장 (JSON)", AppPrefs.growthLog(this), 14f) { logBody.visibility = if (it) View.VISIBLE else View.GONE }
        logBody.visibility = if (logSw.isChecked) View.VISIBLE else View.GONE
        val list = GrowthLog.summaries(this)
        val fmt = java.text.SimpleDateFormat("MM/dd HH:mm", java.util.Locale.KOREA)
        logBody.addView(TextView(this).apply { text = GROWTH_LOG_HELP; textSize = 12f; setTextColor(off) })
        logBody.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, (6 * dp).toInt(), 0, (4 * dp).toInt())
            addView(android.widget.Button(context).apply {
                text = "JSON 내보내기"
                setOnClickListener {
                    if (list.isEmpty()) toast("아직 저장된 기록이 없습니다.")
                    else startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"; putExtra(Intent.EXTRA_TITLE, "성장기록.json")
                    }, REQ_GROWTH_EXPORT)
                }
            })
            addView(android.widget.Button(context).apply {
                text = "모두 지우기"
                setOnClickListener {
                    if (list.isEmpty()) { toast("아직 저장된 기록이 없습니다."); return@setOnClickListener }
                    AlertDialog.Builder(this@MainActivity).setTitle("성장 기록을 모두 지울까요?")
                        .setMessage("지운 기록은 되돌릴 수 없어요. 먼저 내보내기를 추천해요.")
                        .setPositiveButton("지우기") { _, _ -> GrowthLog.clear(this@MainActivity); toast("성장 기록을 지웠습니다.") }
                        .setNegativeButton("취소", null).show()
                }
            })
        })
        logBody.addView(TextView(this).apply {
            textSize = 12f
            text = if (list.isEmpty()) "저장된 개체 없음" else
                "저장된 개체 ${list.size}마리 · ${list.sumOf { it.shots }}장\n" + list.take(100).joinToString("\n") {
                    "· ${it.name}${if (it.grade.isNotEmpty()) " (${it.grade})" else ""}  Lv.${it.fromLv}" +
                        (if (it.toLv != it.fromLv) "→${it.toLv}" else "") + "  ${it.shots}장  ${fmt.format(java.util.Date(it.lastT))}"
                } + if (list.size > 100) "\n… 외 ${list.size - 100}마리" else ""
        })
        val logBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, (10 * dp).toInt(), 0, 0)
            addView(logSw); addView(logBody)
        }
        val sw = makeSwitch("만렙 성장률 예측", AppPrefs.predOn(this), 15f) { logBox.visibility = if (it) View.VISIBLE else View.GONE }
        logBox.visibility = if (sw.isChecked) View.VISIBLE else View.GONE
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * dp).toInt(), (8 * dp).toInt(), (24 * dp).toInt(), (8 * dp).toInt())
            addView(sw)
            addView(TextView(context).apply { text = "\n" + PREDICT_HELP; textSize = 12f })
            addView(logBox)
        }
        AlertDialog.Builder(this)
            .setTitle("만렙 성장률 예측")
            .setView(android.widget.ScrollView(this).apply { addView(box) })
            .setNegativeButton("취소", null)
            .setPositiveButton("저장") { _, _ -> AppPrefs.setPredOn(this, sw.isChecked); AppPrefs.setGrowthLog(this, logSw.isChecked) }
            .show()
    }

    /** 저장 목록(계산 레이어의 [저장])을 JSON 파일로 내보내거나 올린다. PC 프로그램과 같은 형식 */
    private fun openPresetFiles() {
        val n = AppPrefs.presets(this).size
        AlertDialog.Builder(this)
            .setTitle("저장 목록 내보내기 / 올리기")
            .setMessage("저장한 소환수 ${n}개.\n\n내보내기: JSON 파일로 저장 (백업, PC로 옮기기, 친구와 나누기)\n" +
                "올리기: 파일의 소환수를 지금 목록 뒤에 붙입니다 (똑같은 소환수는 건너뜀)")
            .setPositiveButton("내보내기") { _, _ ->
                if (n == 0) toast("저장한 소환수가 없습니다.")
                else startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"; putExtra(Intent.EXTRA_TITLE, "저장목록.json")
                }, REQ_PRESET_EXPORT)
            }
            .setNeutralButton("올리기") { _, _ ->
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                }, REQ_PRESET_IMPORT)
            }
            .setNegativeButton("닫기", null)
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (resultCode != RESULT_OK) return
        runCatching {
            when (requestCode) {
                REQ_PRESET_EXPORT -> {
                    val list = AppPrefs.presets(this)
                    contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(Preset.listToJson(list)) }
                    toast("${list.size}개를 저장했습니다.")
                }
                REQ_GROWTH_EXPORT -> {
                    contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(GrowthLog.exportJson(this)) }
                    toast("성장 기록 ${GrowthLog.summaries(this).size}마리를 저장했습니다.")
                }
                REQ_PRESET_IMPORT -> {
                    // 엉뚱한 큰 파일을 골라도 멈추지 않게 1MB 까지만 읽는다
                    val bytes = contentResolver.openInputStream(uri)!!.use { it.readNBytesCompat(1 shl 20) }
                    val incoming = Preset.listFromJson(String(bytes, Charsets.UTF_8))
                    require(incoming.isNotEmpty()) { "저장 목록 파일이 아니거나 비어 있습니다" }
                    val (merged, added) = Preset.merge(AppPrefs.presets(this), incoming)
                    AppPrefs.setPresets(this, merged)
                    toast("새로 ${added}개를 넣었습니다. (모두 ${merged.size}개)")
                }
            }
        }.onFailure { toast("파일을 처리하지 못했습니다: ${it.message}") }
    }

    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(8192)
        while (true) {
            val n = read(buf); if (n < 0) break
            out.write(buf, 0, n)
            require(out.size() <= max) { "파일이 너무 큽니다 (1MB 이하)" }
        }
        return out.toByteArray()
    }

    private fun toast(msg: String) = android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()

    /** 성장률로 추정: 도감 성장률 4개 → 초기치·만렙S·총능 (참고용, 도감에 저장하지 않음) */
    private fun openEstimate() {
        val dp = resources.displayMetrics.density
        // 결과 표: 칸마다 TextView (한글과 숫자 폭이 달라 글자 정렬로는 안 맞는다)
        val table = TableLayout(this).apply {
            setPadding(0, (12 * dp).toInt(), 0, 0)
            setColumnStretchable(1, true); setColumnStretchable(2, true)
        }
        val score = TextView(this).apply { textSize = 15f; setPadding(0, (8 * dp).toInt(), 0, 0) }
        val labels = listOf("공", "방", "순", "체")
        val inputs = labels.map {
            EditText(this).apply {
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                hint = it
                gravity = Gravity.CENTER
                setSelectAllOnFocus(true)
            }
        }
        fun update() {
            val g = inputs.map { it.text.toString().trim().toDoubleOrNull() ?: 0.0 }.toDoubleArray()
            val e = Calculator.estimate(g)
            table.removeAllViews()
            if (e == null) { score.text = "성장률 4개를 모두 넣으면 결과가 나옵니다."; return }
            Calculator.estimateRows(e).forEachIndexed { r, cells ->
                table.addView(TableRow(this).apply {
                    cells.forEachIndexed { c, t ->
                        addView(TextView(context).apply {
                            text = t
                            textSize = 15f
                            gravity = if (c == 0) Gravity.START else Gravity.END
                            setPadding((8 * dp).toInt(), (2 * dp).toInt(), (8 * dp).toInt(), (2 * dp).toInt())
                            if (r == 0) setTextColor(Color.parseColor("#8A8D93"))
                        })
                    }
                })
            }
            score.text = Calculator.estimateScoreText(e)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            inputs.forEach { addView(it, LinearLayout.LayoutParams(0, -2, 1f)) }
        }
        inputs.forEach { it.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) = update()
        }) }
        update()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * dp).toInt(), (8 * dp).toInt(), (24 * dp).toInt(), 0)
            addView(TextView(context).apply { text = "도감 성장률 (공 · 방 · 순 · 체)"; textSize = 15f })
            addView(row)
            addView(table)
            addView(score)
            addView(TextView(context).apply {
                text = "\n" + Calculator.ESTIMATE_HELP
                textSize = 12f
            })
        }
        AlertDialog.Builder(this)
            .setTitle("성장률로 추정")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("닫기", null)
            .show()
    }

    /** 설정: 내 성장증폭 (종 대비 전투 능력치 계산에 씀) */
    private fun openSettings() {
        val dp = resources.displayMetrics.density
        val input = EditText(this).apply {
            id = View.generateViewId()
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(AppPrefs.pctText(AppPrefs.growthAmp(this@MainActivity)))
            setSelectAllOnFocus(true)
        }
        // 성장증폭 칸은 종 대비 전투 능력치를 켤 때만 보인다
        val ampBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, (12 * dp).toInt(), 0, 0)
            addView(TextView(context).apply { text = "내 성장증폭 (%)"; textSize = 15f })
            addView(input)
            addView(TextView(context).apply {
                text = "캐릭터 능력치의 성장증폭을 넣으면 '종 대비 전투 능력치'가 내 캐릭터 기준으로 계산됩니다."
                textSize = 12f
            })
        }
        // 켜졌는지 한눈에 보이게: 밝은 색 스위치 + 글자로 켜짐/꺼짐
        val on = Color.parseColor("#4FC3F7"); val off = Color.parseColor("#8A8D93")
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        val show = Switch(this).apply {
            id = View.generateViewId()
            textSize = 15f
            setPadding(0, (6 * dp).toInt(), 0, (6 * dp).toInt())
            thumbTintList = ColorStateList(states, intArrayOf(on, Color.parseColor("#D0D2D6")))
            trackTintList = ColorStateList(states, intArrayOf(Color.parseColor("#804FC3F7"), Color.parseColor("#80555960")))
            isChecked = AppPrefs.showCombat(this@MainActivity)
            fun paint(checked: Boolean) {
                text = "종 대비 전투 능력치 보기  " + if (checked) "켜짐" else "꺼짐"
                setTextColor(if (checked) on else off)
                ampBox.visibility = if (checked) View.VISIBLE else View.GONE
            }
            paint(isChecked)
            setOnCheckedChangeListener { _, checked -> paint(checked) }
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * dp).toInt(), (8 * dp).toInt(), (24 * dp).toInt(), 0)
            addView(show)
            addView(ampBox)
        }
        val dlg = AlertDialog.Builder(this)
            .setTitle("성장증폭 설정")
            .setView(box)
            .setNegativeButton("취소", null)
            .setPositiveButton("저장", null)
            .create()
        dlg.setOnShowListener {
            // 잘못된 값이면 창을 닫지 않고 알려 준다
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                AppPrefs.setShowCombat(this, show.isChecked)
                if (!show.isChecked) { dlg.dismiss(); return@setOnClickListener }
                val v = input.text.toString().trim().removeSuffix("%").trim().toDoubleOrNull()
                if (v == null || v !in 0.0..100.0) input.error = "0 ~ 100 사이 숫자를 넣어 주세요"
                else { AppPrefs.setGrowthAmp(this, v); dlg.dismiss() }
            }
        }
        dlg.show()
    }

    private companion object {
        const val REQ_PRESET_EXPORT = 11
        const val REQ_PRESET_IMPORT = 12
        const val REQ_GROWTH_EXPORT = 13
        const val GROWTH_LOG_HELP =
            "[계산]으로 소환수 화면을 읽을 때마다 레벨·능력치를 폰 안에 저장해요.\n" +
            "같은 소환수가 레벨이 오르고 5분 안에 다시 찍히면 같은 개체로 이어 붙이고, 그 밖에는 새 개체로 저장해요. " +
            "같은 화면을 다시 찍으면 촬영 시간만 새로 고쳐요. " +
            "5분 안에 같은 레벨에서 능력치 하나만 다르게 읽히면 잘못 읽은 걸로 보고 마지막 기록을 고쳐요."
        const val PREDICT_HELP =
            "※ 아직 시험 중인 기능이에요. 예측이 정확하지 않을 수 있어요.\n\n" +
            "전설 소환수의 계산 결과 맨 아래에 150렙에서 보일 성장률(게임 화면 표시 기준)의 확률을 보여줘요. 전설보다 낮은 등급은 레벨 하나하나의 운이 커서 예측하지 않아요.\n\n" +
            "지금 능력치에 남은 레벨업 운이 어떻게 나올지 확률로 계산해요. 레벨이 낮을수록 남은 운이 많아 빗나가기 쉽고, 만렙에 가까울수록 정확해져요.\n\n" +
            "전설 74마리의 성장 기록으로 맞춘 값이에요. 잠재력 5성 기준이에요."
    }

    private fun startOverlay() {
        startForegroundService(Intent(this, OverlayService::class.java))
        moveTaskToBack(true)
    }
}
