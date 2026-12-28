package com.sabbir.sonargram

import android.app.Activity
import android.app.AlertDialog
import android.content.*
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.widget.*
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Only the public, anonymised visit snapshot can be shared. */
class VisitProvider:ContentProvider() {
    companion object {
        val uri:Uri=Uri.parse("content://com.sabbir.sonargram.visits/village.txt")
        fun file(ctx:Context)=File(ctx.cacheDir,"village.txt")
    }
    override fun onCreate()=true
    override fun getType(uri:Uri)="text/plain"
    override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor {
        require(uri==VisitProvider.uri && mode=="r")
        return ParcelFileDescriptor.open(file(context!!),ParcelFileDescriptor.MODE_READ_ONLY)
    }
    override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):MatrixCursor {
        require(uri==VisitProvider.uri)
        val f=file(context!!)
        val cols=projection ?: arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE)
        return MatrixCursor(cols).apply { addRow(cols.map { when(it) { OpenableColumns.DISPLAY_NAME->f.name; OpenableColumns.SIZE->f.length(); else->null } }) }
    }
    override fun insert(uri:Uri,values:ContentValues?):Uri?=null
    override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?)=0
    override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?)=0
}

internal class VillageDesk(private val a:Activity,private val g:GameState,private val recovery:Boolean,
    private val overlay:Boolean,private val toggle:()->Unit,private val adopt:(GameState)->Unit,
    private val visit:(GameState)->Unit,private val save:()->Unit,private val lock:(Boolean)->Unit,
    private val board:List<Scores.Entry>,private val best:Long) {
    companion object { const val IMPORT=1290 }
    private fun w(b:String,e:String)=g.words(b,e)
    private fun n(v:Any)=g.number(v)
    private fun note(s:String) { Toast.makeText(a,s,Toast.LENGTH_LONG).show() }
    private fun page(title:String,body:String,actions:List<Pair<String,()->Unit>> = emptyList()) {
        val column=LinearLayout(a).apply { orientation=LinearLayout.VERTICAL; setPadding(36,14,36,12) }
        if(body.isNotEmpty()) column.addView(TextView(a).apply { text=body; textSize=17f; setLineSpacing(4f,1.1f); setTextIsSelectable(true); setPadding(0,6,0,18) })
        val dialog=AlertDialog.Builder(a).setTitle(title).setView(ScrollView(a).apply { addView(column) }).setNegativeButton(w("বন্ধ","Close"),null).create()
        for((name,run) in actions) column.addView(Button(a).apply { text=name; isAllCaps=false; setOnClickListener { dialog.dismiss(); run() } })
        dialog.show()
    }
    private fun <T> work(task:()->T,finish:(T)->Unit) {
        val wait=AlertDialog.Builder(a).setMessage(w("একটু অপেক্ষা করুন…","Please wait…")).setCancelable(false).show()
        lock(true)
        Thread({
            val result=runCatching(task)
            a.runOnUiThread {
                lock(false)
                if(!a.isDestroyed && !a.isFinishing) {
                    wait.dismiss()
                    result.onSuccess(finish).onFailure { note(w("পড়া যায়নি। আবার চেষ্টা করুন।","Could not read this. Try again.")) }
                }
            }
        },"village-desk").start()
    }
    private val week=w("৭ দিনের হিসাব","7-day forecast")
    private val calendar=w("বীজ ও ফসলপঞ্জি","Seed calendar")
    private val tree=w("পরিবারবৃক্ষ","Family trees")
    private val events=w("উৎসবপঞ্জি","Festivals")
    private val history=w("ব্যাকআপ বাছাই","Choose backup")
    private val scores=w("অনলাইন তালিকা","Leaderboard")
    private val visiting=w("বন্ধুর গ্রামে বেড়ানো","Village visits")
    fun open()=page(w("গ্রাম খাতা","Village desk"),g.dateOf(g.dayAbs())+" · "+L10n.seasonLabel(g,g.month),listOf(
        week to ::forecast,calendar to ::seeds,tree to { families() },events to ::fairs,
        (if(overlay) w("গ্রামের অবস্থা বন্ধ করুন","Hide village conditions") else w("গ্রামের অবস্থা দেখুন","Show village conditions")) to toggle,
        history to ::backups,scores to ::leaderboard,visiting to ::visits))

    private fun forecast()=work({ Forecast.week(g) }) { rows ->
        page(week,buildString {
            appendLine(w("বর্তমান মজুত, দর, লোকবল ও উৎপাদন ধরে অনুমান। ঋণ মেয়াদে শোধ ধরেছি। নতুন ফসল বা অপ্রত্যাশিত খরচ বদলাতে পারে।","Estimate using current stock, prices, staff and production. Assumes repayment at maturity. New harvests and unexpected costs may change it."))
            appendLine(w("শুরুর নগদ ৳","Opening cash ৳")+n(g.works.wallet.balance()))
            for(l in g.activeLoans()) appendLine(w("ঋণ ৳","Loan ৳")+n(l.balance)+" · "+n(l.interestPctPerMonth)+w("% মাসিক · মেয়াদ ","% monthly · due ")+g.dateOf((l.dueYear-1)*360+l.dueMonth*30+l.dueDay))
            if(g.v12.bankLoan>0) appendLine(w("ব্যাংক কিস্তি ৳","Bank instalment ৳")+n(g.v12.instalmentDue())+" · "+g.dateOf(g.v12.bankDueDayAbs))
            for(d in rows) with(d) {
                appendLine("\n"+g.dateOf(date)+(if(short) w("  ⚠ ঘাটতি","  ⚠ Shortfall") else ""))
                appendLine(w("আয় ৳","Income ৳")+n(income)+w("  দোকান ও অন্যান্য ","  Shops & other ")+n(shops)+w(" · বিক্রি "," · Sales ")+n(sales)+w(" · খামার "," · Farm ")+n(farm))
                appendLine(w("ব্যয় ৳","Expenses ৳")+n(expense)+w("  বীজ ও উপকরণ ","  Seed & supplies ")+n(supplies)+w(" · কর "," · Tax ")+n(tax)+w(" · কিস্তি "," · Bank ")+n(bank)+w(" · ঋণ "," · Loan ")+n(debts))
                if(interest>0) appendLine(w("ঋণে যোগ সুদ ","Interest added to debt ")+n(interest))
                appendLine(w("মজুরি  ","Wages  ")+wages.entries.joinToString(" · ") { it.key.label(g)+" "+n(it.value) })
                appendLine(w("নগদ ৳","Balance ৳")+n(cash))
            }
            appendLine(w("\nসাত দিনে আয় ৳","\nWeek income ৳")+n(rows.sumOf { it.income })+w(" · ব্যয় ৳"," · Expenses ৳")+n(rows.sumOf { it.expense })+w(" · শেষে ৳"," · Closing ৳")+n(rows.last().cash))
        })
    }
    private fun seeds()=page(calendar,buildString {
        appendLine(L10n.monthLabel(g,g.month)+" · "+L10n.seasonLabel(g,g.month)+w(" · পরিচর্যা পেলে আনুমানিক ফল"," · Estimates for tended plots"))
        for(s in Seeds.all) appendLine("\n"+s.detail(g))
        for(m in 0..11) appendLine("\n"+L10n.monthLabel(g,m)+" · "+L10n.seasonLabel(g,m)+"   "+Seeds.all.filter { Seeds.grade(it.rate(m))>0 }.joinToString { w(it.kit.bn,it.kit.en) })
    })
    fun families(id:Int?=null)=page(tree,buildString {
        fun name(i:Int)=g.villagerById(i)?.name ?: g.lifeMemories.find { it.id==i }?.let { "† "+it.name }
        for(f in g.families) {
            if(id!=null && id !in f.memberIds) continue
            appendLine(f.name+w(" · সঞ্চয় ৳"," · Savings ৳")+n(f.savings)+w(" · সুখ "," · Happiness ")+n(f.happiness)+"%")
            appendLine(if(f.homeX<0) w("নিজস্ব ঘর নেই","No assigned home") else w("ঘর ","Home ")+n(f.homeX)+", "+n(f.homeY))
            var level=-1
            for(b in FamilyTree.branches(g,f)) {
                val label=name(b.id) ?: continue
                if(level!=b.generation) { level=b.generation; appendLine(w("প্রজন্ম ","Generation ")+n(level+1)) }
                val v=g.villagerById(b.id)
                appendLine("   • "+label+if(v==null) "" else " · "+n(v.age)+w(" বছর · "," years · ")+L10n.professionLabel(g,v.job))
                fun links(text:String,set:Set<Int>) { val people=set.mapNotNull(::name); if(people.isNotEmpty()) appendLine("       "+text+"  "+people.joinToString()) }
                links(w("বাবা-মা","Parents"),b.parents); links(w("সঙ্গী","Spouse"),b.spouses); links(w("সন্তান","Children"),b.children); links(w("ভাইবোন","Siblings"),b.siblings)
            }
            appendLine()
        }
        if(id==null) for(m in g.lifeMemories) {
            appendLine("† "+m.name+" · "+n(m.age)+w(" বছর · প্রয়াত"," years · deceased"))
            m.spouse?.let { appendLine(w("সঙ্গী ","Spouse ")+it) }
            if(m.children.isNotEmpty()) appendLine(w("সন্তান ","Children ")+m.children.joinToString())
        }
        if(isEmpty()) append(w("পরিবারের তথ্য নেই।","No family records."))
    })
    private fun fairs() {
        val today=Festivals.today(g)
        val buttons=mutableListOf<Pair<String,()->Unit>>()
        if(today!=null && !today.claimed(g)) buttons+=w("আজকের পুরস্কার নিন","Claim today's reward") to {
            if(today.claim(g)) { save(); note(w("পুরস্কার পেয়েছেন","Reward collected")) } else note(today.goal.inGame(g))
            fairs()
        }
        page(events,buildString {
            appendLine(w("প্রতি উৎসবে টোকেন ","Tokens per festival ")+n(g.config.festivalTokenReward))
            for(f in Festivals.all.sortedBy { (it.month*30+it.day-g.month*30-g.day+360)%360 }) {
                appendLine("\n"+n(f.day)+" "+L10n.monthLabel(g,f.month)+" · "+L10n.seasonLabel(g,f.month)+" · "+f.name.inGame(g))
                appendLine(f.story.inGame(g)); appendLine(f.goal.inGame(g)+(if(f.claimed(g)) w(" ✓ পুরস্কৃত"," ✓ Claimed") else if(f.active(g)) w(" ★ আজ"," ★ Today") else ""))
            }
        },buttons)
    }
    fun backups()=work({ SaveManager.previews(a) }) { list ->
        val format=DateFormat.getDateTimeInstance()
        fun title(b:SaveManager.Backup)=format.format(Date(b.changed))+"\n"+if(!b.valid) w("নষ্ট · ফেরানো যাবে না","Damaged · unavailable") else
            b.village+" · "+w(Maps.byId(b.map).name,b.map.replace('_',' '))+" · "+g.dateOf(b.date)+"\n"+w("মানুষ ","Population ")+n(b.people)+w(" · ভবন "," · Buildings ")+n(b.buildings)+" · ৳"+n(b.money)
        val damaged=list.filterNot { it.valid }.joinToString("\n\n") { title(it) }
        page(history,if(list.isEmpty()) w("ব্যাকআপ নেই","No backups") else damaged,list.filter { it.valid }.map { b -> title(b) to {
            page(history,title(b)+w("\n\nবর্তমান সেভ ব্যাকআপ রেখে নির্বাচিত গ্রাম ফেরানো হবে।","\n\nYour current save will be backed up before restoring this village."),listOf(w("ফেরত আনো","Restore") to {
                work({ SaveManager.restoreChosen(a,b,if(recovery) null else g) }) { state ->
                    if(state==null) note(w("ব্যাকআপ বদলেছে বা পড়া যায়নি।","Backup changed or unreadable.")) else adopt(state)
                }
            }))
        } })
    }
    private fun leaderboard() {
        val code=Scores.code(g)
        page(scores,buildString {
            appendLine(w("জনসংখ্যা × ১০০ + সুনাম × ১০ + প্রতি পূর্ণ ১০০ টাকায় ১ + অর্জন × ২৫০","Population × 100 + reputation × 10 + one per full ৳100 + achievements × 250"))
            appendLine(w("এখন ","Now ")+n(Scores.points(g))+w(" · এই ফোনের সেরা "," · Device best ")+n(best))
            appendLine(code)
            appendLine(w("কোড পাঠালে সম্পাদক যাচাই করে তালিকা প্রকাশ করেন। স্বয়ংক্রিয় জমা হয় না। সর্বশেষ পাওয়া তালিকা নিচে।","Share your code for manual review and publication. No automatic submission. Last available list below."))
            if(board.isEmpty()) appendLine(w("এখনও তালিকা পাওয়া যায়নি।","No list available yet."))
            board.forEachIndexed { i,r -> appendLine(n(i+1)+". "+r.name+" · "+r.village+" · "+n(r.score)+" · "+r.date) }
        },shareActions(code,false))
    }
    private fun shareActions(code:String,file:Boolean):List<Pair<String,()->Unit>> {
        val actions=mutableListOf<Pair<String,()->Unit>>()
        val error=w("ফোনে এই সুবিধা পাওয়া যায়নি।","Unavailable on this device.")
        if(code.length<=180000) {
            actions+=w("কোড কপি","Copy code") to {
                try {
                    a.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Sonar Gram",code))
                    note(w("কপি হয়েছে","Copied"))
                } catch(e:Exception) { note(error) }
            }
            actions+=w("লেখা শেয়ার","Share text") to {
                try { a.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,code),null)) }
                catch(e:Exception) { note(error) }
            }
        }
        if(file) actions+=w("ফাইল শেয়ার","Share file") to {
            try {
                VisitProvider.file(a).writeText(code)
                val intent=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM,VisitProvider.uri)
                intent.clipData=ClipData.newRawUri("Sonar Gram",VisitProvider.uri)
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                a.startActivity(Intent.createChooser(intent,null))
            } catch(e:Exception) { note(error) }
        }
        return actions
    }
    private fun visits()=page(visiting,w("শুধু দেখার জন্য গ্রামের ছবি ও অবস্থান শেয়ার হবে। নাম, টাকা ও প্রোমো ব্যক্তিগত থাকবে।","Share a read-only map snapshot. Names, funds and promotions stay private."),listOf(
        w("বেড়ানোর কোড বানান","Create visit code") to {
            work({ Visits.code(g) }) { code -> page(visiting,code.take(64)+"… · "+n(code.length)+w(" অক্ষর"," characters"),shareActions(code,true)) }
        },w("কোড বসান","Paste code") to {
            val box=EditText(a).apply { hint="VIS9.…"; maxLines=3; filters=arrayOf(android.text.InputFilter.LengthFilter(Visits.LIMIT+1)) }
            AlertDialog.Builder(a).setTitle(visiting).setView(box).setPositiveButton(w("বেড়াই","Visit")) { _,_->
                val raw=box.text.toString(); read { raw }
            }.setNegativeButton(w("বাতিল","Cancel"),null).show()
        },w("ফাইল খুলুন","Open file") to {
            try { a.startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),IMPORT) }
            catch(e:Exception) { note(w("ফাইল খোলা যায়নি।","Cannot open file.")) }
        }))
    fun read(source:()->String?)=work({ runCatching { source()?.let(Visits::open) }.getOrNull() }) {
        if(it==null) note(w("বেড়ানোর কোড ভুল, অসম্পূর্ণ বা বদলানো হয়েছে।","Visit code is invalid, incomplete or changed.")) else visit(it)
    }
}

