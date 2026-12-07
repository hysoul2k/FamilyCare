package vn.familycare.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import kotlin.math.min

/** Small native design system shared by the manager and child APKs. */
class CareUi(val context:Context,val accent:Int=TEAL) {
 companion object {
  val INK=Color.rgb(21,40,53);val MUTED=Color.rgb(108,126,138);val BG=Color.rgb(244,247,250)
  val TEAL=Color.rgb(0,124,121);val NAVY=Color.rgb(19,48,65);val LINE=Color.rgb(228,235,239)
  val MINT=Color.rgb(224,244,237);val ORANGE=Color.rgb(238,153,65);val RED=Color.rgb(191,62,77)
 }
 fun dp(n:Int)=(n*context.resources.displayMetrics.density+.5f).toInt()
 fun shape(color:Int,radius:Int=22,stroke:Int?=null)=GradientDrawable().apply{setColor(color);cornerRadius=dp(radius).toFloat();stroke?.let{setStroke(dp(1),it)}}
 fun column(pad:Int=0)=LinearLayout(context).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(pad),dp(pad),dp(pad),dp(pad))}
 fun row()=LinearLayout(context).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
 fun space(parent:LinearLayout,height:Int=12){parent.addView(View(context),LinearLayout.LayoutParams(1,dp(height)))}
 fun text(parent:LinearLayout,value:String,size:Float=14f,color:Int=INK,bold:Boolean=false):TextView=TextView(context).apply{
  text=value;textSize=size;setTextColor(color);typeface=Typeface.create(if(bold)"sans-serif-medium" else "sans-serif",if(bold)Typeface.BOLD else Typeface.NORMAL)
  setLineSpacing(dp(3).toFloat(),1f);includeFontPadding=false
  parent.addView(this,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(4);bottomMargin=dp(4)})
 }
 fun eyebrow(parent:LinearLayout,value:String,color:Int=accent)=text(parent,value,10f,color,true).apply{letterSpacing=.16f}
 fun heading(parent:LinearLayout,title:String,subtitle:String?=null){space(parent,8);text(parent,title,27f,INK,true);subtitle?.let{text(parent,it,13f,MUTED)};space(parent,12)}
 fun card(parent:LinearLayout,color:Int=Color.WHITE,pad:Int=18,body:LinearLayout.()->Unit):LinearLayout {
  val box=column(pad).apply{background=shape(color);if(color==Color.WHITE)elevation=dp(1).toFloat()}
  parent.addView(box,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(14)})
  box.body();return box
 }
 fun section(parent:LinearLayout,title:String,trailing:String?=null,action:(()->Unit)?=null){
  val r=row();val t=text(r,title,17f,INK,true);t.layoutParams=LinearLayout.LayoutParams(0,-2,1f)
  if(trailing!=null){text(r,trailing,12f,accent,true).apply{layoutParams=LinearLayout.LayoutParams(-2,-2);setPadding(dp(8),dp(12),0,dp(12));minHeight=dp(48);gravity=Gravity.CENTER;if(action!=null)setOnClickListener{action()}}}
  parent.addView(r,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10);topMargin=dp(4)})
 }
 fun button(parent:LinearLayout,label:String,primary:Boolean=true,enabled:Boolean=true,icon:String?=null,action:()->Unit):Button=Button(context).apply{
  text=label;isAllCaps=false;textSize=14f;typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);minHeight=dp(50)
  stateListAnimator=null;elevation=0f
  setPadding(dp(16),dp(10),dp(16),dp(10));setTextColor(if(primary)Color.WHITE else accent)
  background=RippleDrawable(ColorStateList.valueOf(0x22000000),shape(if(primary)accent else Color.rgb(235,245,245),14),null)
  isEnabled=enabled;alpha=if(enabled)1f else .45f
  parent.addView(this,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8)})
  setOnClickListener{action()}
 }
 fun field(parent:LinearLayout,label:String,initial:String="",type:Int=InputType.TYPE_CLASS_TEXT):EditText {
  text(parent,label,12f,MUTED,true)
  return EditText(context).apply{
   setText(initial);hint=label;textSize=15f;inputType=type;isSingleLine=true;setTextColor(INK);setHintTextColor(MUTED)
   setPadding(dp(14),dp(13),dp(14),dp(13));minHeight=dp(52);background=shape(BG,12,LINE)
   parent.addView(this,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(12)})
  }
 }
 fun pill(parent:LinearLayout,label:String,color:Int=accent){
  text(parent,label,11f,color,true).apply{background=shape(if(color==RED)0xFFFFEDEF.toInt() else if(color==Color.WHITE)0x22FFFFFF else MINT,8);setPadding(dp(10),dp(6),dp(10),dp(6));layoutParams=LinearLayout.LayoutParams(-2,-2).apply{topMargin=dp(5);bottomMargin=dp(5)}}
 }
 fun iconButton(parent:LinearLayout,name:String,label:String,action:()->Unit){
  val v=CareIcon(context,name,accent).apply{contentDescription=label;background=shape(Color.WHITE,16);setPadding(dp(12),dp(12),dp(12),dp(12));setOnClickListener{action()}}
  parent.addView(v,LinearLayout.LayoutParams(dp(48),dp(48)).apply{leftMargin=dp(8)})
 }
 fun item(parent:LinearLayout,icon:String,title:String,subtitle:String,color:Int=accent,action:(()->Unit)?=null){
  val r=row().apply{setPadding(0,dp(10),0,dp(10));minimumHeight=dp(64)}
  r.addView(CareIcon(context,icon,color).apply{background=shape(BG,14);setPadding(dp(11),dp(11),dp(11),dp(11))},LinearLayout.LayoutParams(dp(44),dp(44)))
  val c=column().apply{setPadding(dp(12),0,dp(8),0)};text(c,title,14f,INK,true);text(c,subtitle,12f,MUTED)
  r.addView(c,LinearLayout.LayoutParams(0,-2,1f))
  if(action!=null){r.addView(CareIcon(context,"chevron",MUTED),LinearLayout.LayoutParams(dp(18),dp(18)));r.isClickable=true;r.setOnClickListener{action()}}
  parent.addView(r,LinearLayout.LayoutParams(-1,-2))
 }
 fun divider(parent:LinearLayout){parent.addView(View(context).apply{setBackgroundColor(LINE)},LinearLayout.LayoutParams(-1,dp(1)).apply{topMargin=dp(5);bottomMargin=dp(5)})}
 fun empty(parent:LinearLayout,icon:String,title:String,detail:String,buttonLabel:String?=null,action:(()->Unit)?=null){
  card(parent){val center=column().apply{gravity=Gravity.CENTER_HORIZONTAL};center.addView(CareIcon(context,icon,accent).apply{background=shape(MINT,24);setPadding(dp(18),dp(18),dp(18),dp(18))},LinearLayout.LayoutParams(dp(76),dp(76)).apply{gravity=Gravity.CENTER;bottomMargin=dp(12)})
   text(center,title,18f,INK,true).gravity=Gravity.CENTER;text(center,detail,13f,MUTED).gravity=Gravity.CENTER;addView(center)
   if(buttonLabel!=null&&action!=null)button(this,buttonLabel,action=action)
  }
 }
 fun navigation(labels:List<String>,icons:List<String>,selected:Int,onSelect:(Int)->Unit):LinearLayout=row().apply{
  setPadding(dp(8),dp(10),dp(8),dp(8));setBackgroundColor(Color.WHITE);elevation=dp(12).toFloat()
  labels.forEachIndexed{i,label->val col=column().apply{gravity=Gravity.CENTER;minimumHeight=dp(56);contentDescription=label;isSelected=selected==i;isClickable=true;setOnClickListener{onSelect(i)}}
   col.addView(CareIcon(context,icons[i],if(selected==i)accent else MUTED).apply{if(selected==i)background=shape(MINT,10);setPadding(dp(10),dp(4),dp(10),dp(4))},LinearLayout.LayoutParams(dp(48),dp(30)))
   text(col,label,10f,if(selected==i)accent else MUTED,selected==i).gravity=Gravity.CENTER
   addView(col,LinearLayout.LayoutParams(0,-2,1f))}
 }
 fun hero(parent:LinearLayout,kicker:String,title:String,body:String,icon:String="shield"){
  card(parent,NAVY,22){val r=row();val c=column();eyebrow(c,kicker,0xFF9EE3D4.toInt());text(c,title,25f,Color.WHITE,true);r.addView(c,LinearLayout.LayoutParams(0,-2,1f));r.addView(CareIcon(context,icon,0xFFA3E6D5.toInt()),LinearLayout.LayoutParams(dp(52),dp(52)));addView(r);space(this,12);text(this,body,13f,0xFFBDCED6.toInt())}
 }
}

class CareRing(context:Context,var fraction:Float,var value:String,var caption:String,val tint:Int=CareUi.TEAL):View(context){
 private val p=Paint(Paint.ANTI_ALIAS_FLAG)
 init{contentDescription="$value, $caption";setLayerType(LAYER_TYPE_SOFTWARE,null)}
 override fun onDraw(c:Canvas){super.onDraw(c);val size=min(width,height).toFloat();val cx=width/2f;val cy=height/2f;val r=size*.41f
  p.style=Paint.Style.STROKE;p.strokeWidth=size*.045f;p.strokeCap=Paint.Cap.ROUND;p.color=CareUi.LINE;c.drawCircle(cx,cy,r,p)
  p.color=tint;c.drawArc(cx-r,cy-r,cx+r,cy+r,-90f,360f*fraction.coerceIn(0f,1f),false,p)
  p.style=Paint.Style.FILL;p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.create("sans-serif",Typeface.BOLD);p.textSize=size*.19f;p.color=CareUi.INK;c.drawText(value,cx,cy+size*.025f,p)
  p.typeface=Typeface.create("sans-serif",Typeface.NORMAL);p.textSize=size*.065f;p.color=CareUi.MUTED;c.drawText(caption,cx,cy+size*.14f,p)
 }
}

/** Vector icon set, rendered by Canvas: no network or bitmap assets. */
class CareIcon(context:Context,val name:String,val tint:Int):View(context){
 private val p=Paint(Paint.ANTI_ALIAS_FLAG)
 override fun onDraw(canvas:Canvas){super.onDraw(canvas);val w=(width-paddingLeft-paddingRight).toFloat();val h=(height-paddingTop-paddingBottom).toFloat();if(w<=0||h<=0)return
  canvas.save();canvas.translate(paddingLeft.toFloat(),paddingTop.toFloat());canvas.scale(w/24,h/24);p.color=tint;p.strokeWidth=1.7f;p.style=Paint.Style.STROKE;p.strokeCap=Paint.Cap.ROUND;p.strokeJoin=Paint.Join.ROUND
  fun line(x:Float,y:Float,a:Float,b:Float)=canvas.drawLine(x,y,a,b,p)
  fun path(vararg pts:Float){val q=Path();q.moveTo(pts[0],pts[1]);for(i in 2 until pts.size step 2)q.lineTo(pts[i],pts[i+1]);canvas.drawPath(q,p)}
  fun circle(x:Float,y:Float,r:Float)=canvas.drawCircle(x,y,r,p)
  when(name){
   "home"->{path(3f,10f,12f,3f,21f,10f);path(5f,9f,5f,21f,10f,21f,10f,14f,14f,14f,14f,21f,19f,21f,19f,9f)}
   "phone","device"->{canvas.drawRoundRect(6f,2f,18f,22f,3f,3f,p);line(10f,5f,14f,5f);line(11f,19f,13f,19f)}
   "bell"->{path(5f,16f,7f,13f,7f,9f,8f,5f,12f,3f,16f,5f,17f,9f,17f,13f,19f,16f,5f,16f);canvas.drawArc(9f,16f,15f,22f,15f,150f,false,p)}
   "family","people"->{circle(9f,7f,3f);canvas.drawArc(2f,12f,16f,24f,180f,180f,false,p);circle(18f,9f,2f);canvas.drawArc(15f,14f,23f,22f,200f,140f,false,p)}
   "shield"->{path(12f,2f,21f,6f,20f,14f,17f,19f,12f,22f,7f,19f,4f,14f,3f,6f,12f,2f);path(8f,12f,11f,15f,16f,9f)}
   "clock"->{circle(12f,12f,9f);path(12f,6f,12f,12f,16f,14f)}
   "pin"->{val q=Path();q.moveTo(12f,22f);q.cubicTo(-4f,8f,6f,-2f,12f,3f);q.cubicTo(19f,-2f,28f,8f,12f,22f);canvas.drawPath(q,p);circle(12f,9f,2f)}
   "check"->path(5f,12f,10f,17f,20f,6f)
   "plus"->{line(12f,5f,12f,19f);line(5f,12f,19f,12f)}
   "chevron"->path(9f,5f,16f,12f,9f,19f)
   "arrow"->{path(14f,5f,7f,12f,14f,19f);line(7f,12f,21f,12f)}
   "refresh"->{canvas.drawArc(4f,4f,20f,20f,40f,285f,false,p);path(20f,3f,20f,9f,14f,9f)}
   "lock"->{canvas.drawRoundRect(5f,10f,19f,22f,2f,2f,p);canvas.drawArc(8f,2f,16f,16f,180f,180f,false,p);line(12f,15f,12f,18f)}
   "grid"->{for(x in listOf(3f,14f))for(y in listOf(3f,14f))canvas.drawRoundRect(x,y,x+7,y+7,2f,2f,p)}
   "heart"->{val q=Path();q.moveTo(12f,21f);q.cubicTo(-8f,8f,8f,-4f,12f,6f);q.cubicTo(18f,-4f,31f,8f,12f,21f);canvas.drawPath(q,p)}
   "book"->{path(12f,6f,7f,3f,2f,4f,2f,20f,7f,19f,12f,22f,17f,19f,22f,20f,22f,4f,17f,3f,12f,6f,12f,22f)}
   "logout"->{path(10f,3f,4f,3f,4f,21f,10f,21f);line(10f,12f,22f,12f);path(17f,7f,22f,12f,17f,17f)}
   else->{circle(12f,12f,9f);line(12f,11f,12f,17f);circle(12f,7f,.4f)}
  };canvas.restore()
 }
}
