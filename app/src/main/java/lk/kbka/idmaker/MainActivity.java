package lk.kbka.idmaker;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.text.*;
import android.util.AtomicFile;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import org.json.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public class MainActivity extends Activity {
    private static final int GOLD=0xffe8bd58, WHITE=0xfff4f1e9, MUTED=0xffb7b3aa, BG=0xff101014, PANEL=0xff202027;
    private static final int HOME=0, EDITOR=1, MEMBERS=2, INSTRUCTORS=3;
    private int screen=HOME;
    private String category="lifetime", grade="A", loadedTemplate="lifetime";
    private static final int PICK_PHOTO=101, SAVE_FILE=102, RESTORE=103;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private LinearLayout root, list;
    private EditText name,number,date,search;
    private ImageView frontView,backView;
    private Bitmap front,back,photo,preview,homeBackground;
    private float zoom=1f, panX=.5f, panY=.5f;
    private boolean loading=false, isList=false, busy=false;
    private String recordId=null;
    private JSONArray records=new JSONArray();
    private File pendingFile;
    
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable updatePreview=()->refreshPreview();
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        try {front=loadAsset("front.png"); back=loadAsset("back.png"); readRecords();}
        catch(Exception ex){new AlertDialog.Builder(this).setTitle("Unable to start").setMessage(ex.toString()).setPositiveButton("Close",(d,w)->finish()).show();return;}
        if(state!=null){
            try {
                String pending=state.getString("pendingFile"); if(pending!=null)pendingFile=new File(pending);
                String restoredCategory=state.getString("category","lifetime");
                if(!switchCategory(restoredCategory)) {showHome();return;}
                grade=validGrade(state.getString("grade","A"));
                int page=state.getInt("screen",state.getBoolean("isList")?MEMBERS:EDITOR);
                if(page==HOME)showHome();
                else if(page==INSTRUCTORS)showInstructors();
                else if(page==MEMBERS)showList();
                else { JSONObject draft=new JSONObject(state.getString("draft","{}")); showEditor(draft);
                    String draftPhoto=state.getString("draftPhoto"); if(draftPhoto!=null){photo=BitmapFactory.decodeFile(draftPhoto);refreshPreview();} }
            } catch(Exception ex){showHome();}
        } else showHome();
    }
    @Override protected void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);
        try {
            state.putString("category",category);state.putString("grade",grade);state.putInt("screen",screen); state.putBoolean("isList",isList);
            if(pendingFile!=null)state.putString("pendingFile",pendingFile.getAbsolutePath());
            if(screen==EDITOR&&name!=null){JSONObject draft=collect(false);if(recordId==null)draft.remove("id");state.putString("draft",draft.toString());
                if(photo!=null){File f=new File(getCacheDir(),"draft_photo.png");try(OutputStream o=new FileOutputStream(f)){photo.compress(Bitmap.CompressFormat.PNG,100,o);}state.putString("draftPhoto",f.getAbsolutePath());}}
        }catch(Exception ignored){}
    }
    @Override protected void onDestroy(){handler.removeCallbacks(updatePreview);worker.shutdown();super.onDestroy();}
    private Bitmap loadAsset(String file)throws IOException{try(InputStream in=getAssets().open(file)){Bitmap b=BitmapFactory.decodeStream(in);if(b==null)throw new IOException(file);return b;}}
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private LinearLayout vertical(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void space(LinearLayout l,int h){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private Button button(String s,boolean primary,View.OnClickListener action){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(14);b.setTextColor(primary?0xff18120b:WHITE);b.setBackground(bg(primary?GOLD:0xff34343e,12));b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setPadding(dp(8),dp(6),dp(8),dp(6));b.setOnClickListener(v->{if(!busy)action.onClick(v);else toast("Export in progress");});return b;}
    private void buttons(LinearLayout parent,Button... items){LinearLayout row=horizontal();for(int i=0;i<items.length;i++){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);if(i>0)p.leftMargin=dp(8);row.addView(items[i],p);}add(parent,row);space(parent,8);}
    private void base(String subtitle){ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);root=vertical();root.setPadding(dp(16),dp(18),dp(16),dp(24));scroll.addView(root,new ScrollView.LayoutParams(-1,-2));setContentView(scroll);LinearLayout head=horizontal();ImageView icon=new ImageView(this);icon.setImageResource(lk.kbka.idmaker.R.drawable.ic_logo);head.addView(icon,new LinearLayout.LayoutParams(dp(48),dp(48)));LinearLayout labels=vertical();labels.setPadding(dp(12),0,0,0);add(labels,text("KBKA ID Maker",24,GOLD,true));add(labels,text(subtitle,13,MUTED,false));head.addView(labels,new LinearLayout.LayoutParams(0,-2,1));add(root,head);space(root,18);}
    // The two new modules share this home shell; existing membership screens keep their original layout.
    private void clearEditorViews(){
        handler.removeCallbacks(updatePreview); name=null; number=null; date=null; search=null;
        frontView=null; backView=null; preview=null; photo=null; recordId=null; list=null;
        loading=false; isList=false;
    }
    private GradientDrawable outlined(int color,int stroke,int radius){
        GradientDrawable d=bg(color,radius);d.setStroke(dp(1),stroke);return d;
    }
    private TextView centered(String value,int size,int color,boolean bold){
        TextView t=text(value,size,color,bold);t.setGravity(Gravity.CENTER);return t;
    }
    private LinearLayout menuShell(){
        FrameLayout frame=new FrameLayout(this);frame.setBackgroundColor(BG);
        if(homeBackground==null){try{homeBackground=loadAsset("home_background.jpg");}catch(IOException ignored){}}
        if(homeBackground!=null){ImageView image=new ImageView(this);image.setImageBitmap(homeBackground);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);frame.addView(image,new FrameLayout.LayoutParams(-1,-1));}
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);frame.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout wrapper=vertical();wrapper.setGravity(Gravity.CENTER_HORIZONTAL|Gravity.CENTER_VERTICAL);wrapper.setPadding(dp(20),dp(28),dp(20),dp(28));scroll.addView(wrapper,new ScrollView.LayoutParams(-1,-2));
        LinearLayout content=new LinearLayout(this){@Override protected void onMeasure(int w,int h){int width=Math.min(MeasureSpec.getSize(w),dp(540));super.onMeasure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),h);}};
        content.setOrientation(LinearLayout.VERTICAL);content.setGravity(Gravity.CENTER_HORIZONTAL);wrapper.addView(content,new LinearLayout.LayoutParams(-1,-2));
        setContentView(frame);root=content;
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.kbi_home_logo);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);logo.setContentDescription("Karate Budokan International World logo");
        GradientDrawable circle=new GradientDrawable();circle.setColor(0xff050505);circle.setShape(GradientDrawable.OVAL);logo.setBackground(circle);logo.setClipToOutline(true);content.addView(logo,new LinearLayout.LayoutParams(dp(116),dp(116)));
        space(content,18);TextView brand=centered("KANTHO BUDOKAN",24,GOLD,true);brand.setLetterSpacing(.04f);add(content,brand);
        TextView association=centered("KARATE ASSOCIATION  ·  SRI LANKA",11,WHITE,true);association.setLetterSpacing(.08f);add(content,association);
        space(content,16);View line=new View(this);line.setBackgroundColor(0xffb78c3b);content.addView(line,new LinearLayout.LayoutParams(dp(72),dp(2)));space(content,20);return content;
    }
    private void moduleTile(LinearLayout parent,String title,String subtitle,String mark,boolean active,Runnable action){
        LinearLayout tile=horizontal();tile.setPadding(dp(15),dp(17),dp(13),dp(17));tile.setMinimumHeight(dp(96));
        StateListDrawable states=new StateListDrawable();states.addState(new int[]{android.R.attr.state_pressed},outlined(0xff3b2920,GOLD,16));states.addState(new int[]{android.R.attr.state_focused},outlined(0xff302722,GOLD,16));states.addState(new int[]{},outlined(active?0xf5221d16:0xf51a1b20,active?0xffc3974c:0xff4e4440,16));tile.setBackground(states);
        TextView icon=centered(mark,active?23:20,active?GOLD:WHITE,true);icon.setBackground(bg(active?0xff49371e:0xff393033,12));tile.addView(icon,new LinearLayout.LayoutParams(dp(48),dp(48)));
        LinearLayout labels=vertical();labels.setPadding(dp(13),0,dp(8),0);TextView heading=text(title,17,WHITE,true);add(labels,heading);space(labels,5);add(labels,text(subtitle,12,MUTED,false));tile.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        TextView arrow=centered("›",29,GOLD,false);tile.addView(arrow,new LinearLayout.LayoutParams(dp(22),-2));
        tile.setFocusable(true);tile.setClickable(true);tile.setContentDescription(title+". "+subtitle);tile.setOnClickListener(v->action.run());add(parent,tile);space(parent,12);
    }
    private void showHome(){
        clearEditorViews();screen=HOME;LinearLayout p=menuShell();
        add(p,centered("ID Card Maker",28,WHITE,true));space(p,6);add(p,centered("Select a card category",14,MUTED,false));space(p,26);
        moduleTile(p,"Instructors / Examiners","Create instructor and examiner ID cards","IE",false,()->showInstructors());
        moduleTile(p,"Lifetime Membership","Create and manage lifetime member cards","ID",true,()->openCategory("lifetime"));
        space(p,22);add(p,centered("KBKA  •  ID MANAGEMENT  •  v1.3",10,MUTED,true));
    }
    private void showInstructors(){
        clearEditorViews();screen=INSTRUCTORS;LinearLayout p=menuShell();
        add(p,centered("Instructors / Examiners",24,WHITE,true));space(p,16);
        moduleTile(p,"Instructor","A, B or C Grade • 2-year validity","IN",true,()->openCategory("instructor"));
        moduleTile(p,"Examiner","Examiner ID • 2-year validity","EX",true,()->openCategory("examiner"));
        space(p,8);add(p,button("‹  Back to main menu",false,v->showHome()));
    }
    private boolean lifetime(){return "lifetime".equals(category);}
    private boolean instructor(){return "instructor".equals(category);}
    private String validGrade(String g){return "B".equals(g)||"C".equals(g)?g:"A";}
    private String categoryTitle(){return lifetime()?"Lifetime Membership":instructor()?"Instructor":"Examiner";}
    private String backupFormat(){return lifetime()?"KBKA-ID-Maker-v1":"KBKA-ID-Maker-"+category+"-v1";}
    private boolean switchCategory(String next){
        if(!"lifetime".equals(next)&&!"instructor".equals(next)&&!"examiner".equals(next))next="lifetime";
        if(category.equals(next))return true;
        String old=category;JSONArray oldRecords=records;
        try{category=next;records=new JSONArray();readRecords();grade="A";return true;}
        catch(Exception ex){category=old;records=oldRecords;error(ex);return false;}
    }
    private void openCategory(String next){if(switchCategory(next)){grade="A";showEditor(null);}}
    private void parentMenu(){if(lifetime())showHome();else showInstructors();}
    private void loadTemplates()throws IOException{
        String prefix=instructor()?"ins"+grade.toLowerCase(Locale.ROOT):"exa";
        String key=lifetime()?"lifetime":prefix;if(key.equals(loadedTemplate)&&front!=null&&back!=null)return;
        Bitmap f=loadAsset(lifetime()?"front.png":prefix+"_front.png");
        Bitmap b=loadAsset(lifetime()?"back.png":prefix+"_back.png");
        front=f;back=b;loadedTemplate=key;
    }
    private LinearLayout section(String heading){LinearLayout p=vertical();p.setBackground(bg(PANEL,16));p.setPadding(dp(14),dp(14),dp(14),dp(14));add(root,p);add(p,text(heading,18,GOLD,true));space(p,10);return p;}
    private EditText field(LinearLayout p,String label,String hint){add(p,text(label,13,MUTED,true));EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(16);e.setTextColor(WHITE);e.setHintTextColor(0xff888892);e.setHint(hint);e.setSelectAllOnFocus(false);e.setPadding(dp(12),dp(11),dp(12),dp(11));e.setBackground(bg(0xff141419,9));add(p,e);space(p,10);return e;}
    private ImageView cardImage(LinearLayout p){ImageView v=new ImageView(this);v.setAdjustViewBounds(true);v.setScaleType(ImageView.ScaleType.FIT_CENTER);add(p,v);return v;}
    private void showEditor(JSONObject r){handler.removeCallbacks(updatePreview);loading=true;screen=EDITOR;isList=false;photo=null;zoom=1;panX=.5f;panY=.5f;recordId=r==null?null:r.optString("id",null);grade=instructor()?validGrade(r==null?"A":r.optString("grade","A")):"A";
        try{loadTemplates();}catch(IOException ex){loading=false;error(ex);parentMenu();return;}base(categoryTitle());
        add(root,button(lifetime()?"‹  Main menu":"‹  Instructors / Examiners",false,v->confirmNavigate(()->parentMenu())));space(root,10);
        buttons(root,button("New card",false,v->confirmNavigate(()->showEditor(null))),button(lifetime()?"Saved members":"Saved cards",false,v->confirmNavigate(()->showList())));
        LinearLayout p=section((recordId==null?"New ":"Edit ")+(lifetime()?"lifetime member":instructor()?"instructor":"examiner"));
        if(instructor()){
            add(p,text("Instructor grade",13,MUTED,true));
            RadioGroup group=new RadioGroup(this);group.setOrientation(RadioGroup.HORIZONTAL);
            for(String g:new String[]{"A","B","C"}){RadioButton choice=new RadioButton(this);choice.setId(View.generateViewId());choice.setText("Grade "+g);choice.setTextColor(WHITE);choice.setTag(g);group.addView(choice,new RadioGroup.LayoutParams(0,-2,1));if(g.equals(grade))group.check(choice.getId());}
            add(p,group);space(p,10);group.setOnCheckedChangeListener((rg,checked)->{View choice=rg.findViewById(checked);if(choice==null||loading)return;String old=grade;if(busy){loading=true;for(int i=0;i<group.getChildCount();i++)if(old.equals(group.getChildAt(i).getTag()))group.check(group.getChildAt(i).getId());loading=false;toast("Export in progress");return;}grade=validGrade((String)choice.getTag());try{loadTemplates();backView.setImageBitmap(back);refreshPreview();}catch(IOException ex){grade=old;loading=true;for(int i=0;i<group.getChildCount();i++)if(old.equals(group.getChildAt(i).getTag()))group.check(group.getChildAt(i).getId());loading=false;error(ex);}});
        }
        name=field(p,"Member’s full name","Enter full name");number=lifetime()?field(p,"Membership number","KBKA-LM-0001"):new EditText(this);date=field(p,"Date of issue","DD/MM/YYYY");date.setFocusable(false);date.setOnClickListener(v->pickDate());
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(100)});number.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});
        name.setText(r==null?"":r.optString("name"));number.setText(r==null?(lifetime()?nextNumber():UUID.randomUUID().toString()):r.optString("number"));date.setText(r==null?today():r.optString("date",today()));
        if(r!=null){try{photo=decodePhoto(r.optString("photo"));zoom=(float)r.optDouble("zoom",1);panX=(float)r.optDouble("x",.5);panY=(float)r.optDouble("y",.5);}catch(Exception ex){toast("Saved photo could not be opened");}}
        buttons(p,button("Choose photo",true,v->choosePhoto()),button("Adjust photo",false,v->adjustPhoto()));
        buttons(p,button("Remove photo",false,v->{photo=null;refreshPreview();}),button(lifetime()?"Save member":"Save card",true,v->saveMember()));
        add(p,text("Validity: "+(lifetime()?"LIFETIME":"2 YEARS")+"  •  Front and back template locked",12,MUTED,false));space(root,14);
        LinearLayout q=section("Live card preview");add(q,text("FRONT",12,MUTED,true));space(q,6);frontView=cardImage(q);space(q,14);add(q,text("BACK",12,MUTED,true));space(q,6);backView=cardImage(q);backView.setImageBitmap(back);space(q,10);add(q,text("85.60 × 53.98 mm  •  2022 × 1275 px per side",12,MUTED,false));space(root,14);
        LinearLayout exports=section("Export & print");buttons(exports,button("Save PDF",true,v->export("pdf",false)),button("Share PDF",false,v->export("pdf",true)));buttons(exports,button("Front PNG",false,v->export("front",false)),button("Back PNG",false,v->export("back",false)));add(exports,text("PDF: two pages, actual card size. Print at 100% (Actual size).",12,MUTED,false));
        TextWatcher watch=new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){if(!loading){handler.removeCallbacks(updatePreview);handler.postDelayed(updatePreview,150);}}public void afterTextChanged(Editable e){}};name.addTextChangedListener(watch);number.addTextChangedListener(watch);date.addTextChangedListener(watch);loading=false;refreshPreview();root.setFocusableInTouchMode(true);root.requestFocus();
    }
    private String today(){return new SimpleDateFormat("dd/MM/yyyy",Locale.US).format(new Date());}
    private void pickDate(){Calendar c=Calendar.getInstance();try{SimpleDateFormat f=new SimpleDateFormat("dd/MM/yyyy",Locale.US);c.setTime(f.parse(date.getText().toString()));}catch(Exception ignored){}new DatePickerDialog(this,(v,y,m,d)->date.setText(String.format(Locale.US,"%02d/%02d/%04d",d,m+1,y)),c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show();}
    private void choosePhoto(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK_PHOTO);}
    private Bitmap decodePhoto(String s){if(s.isEmpty())return null;byte[] bytes=Base64.decode(s,Base64.DEFAULT);return BitmapFactory.decodeByteArray(bytes,0,bytes.length);}
    private Bitmap readPhoto(Uri uri)throws IOException{
        if(Build.VERSION.SDK_INT>=28){return ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),uri),(decoder,info,source)->{int w=info.getSize().getWidth(),h=info.getSize().getHeight();float scale=Math.min(1f,1600f/Math.max(w,h));decoder.setTargetSize(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)));decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);});}
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1800)o.inSampleSize*=2;o.inJustDecodeBounds=false;Bitmap b;try(InputStream in=getContentResolver().openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,o);}if(b==null)throw new IOException("Invalid photo");return b;
    }
    private void adjustPhoto(){if(photo==null){toast("Choose a photo first");return;}final float oldZoom=zoom,oldX=panX,oldY=panY;LinearLayout p=vertical();p.setPadding(dp(20),dp(10),dp(20),dp(10));ImageView sample=cardImage(p);sample.setImageBitmap(renderSmall(name.getText().toString(),number.getText().toString(),date.getText().toString(),photo,zoom,panX,panY));String[] labels={"Zoom","Horizontal position","Vertical position"};int[] vals={Math.round((zoom-1)*100),Math.round(panX*100),Math.round(panY*100)};for(int i=0;i<3;i++){final int k=i;add(p,text(labels[i],13,WHITE,false));SeekBar s=new SeekBar(this);s.setMax(i==0?200:100);s.setProgress(vals[i]);add(p,s);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int value,boolean from){if(k==0)zoom=1+value/100f;else if(k==1)panX=value/100f;else panY=value/100f;sample.setImageBitmap(renderSmall(name.getText().toString(),number.getText().toString(),date.getText().toString(),photo,zoom,panX,panY));}});}
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Photo crop").setView(p).setPositiveButton("Apply",(a,b)->refreshPreview()).setNegativeButton("Cancel",(a,b)->{zoom=oldZoom;panX=oldX;panY=oldY;refreshPreview();}).create();d.setOnCancelListener(a->{zoom=oldZoom;panX=oldX;panY=oldY;refreshPreview();});d.show();}
    private void refreshPreview(){if(screen!=EDITOR||isList||frontView==null||loading)return;Bitmap b=renderSmall(name.getText().toString(),number.getText().toString(),date.getText().toString(),photo,zoom,panX,panY);frontView.setImageBitmap(b);preview=b;}
    private Bitmap renderSmall(String n,String id,String dt,Bitmap pic,float z,float x,float y){return renderAt(n,id,dt,pic,z,x,y,1011,638);}
    private Bitmap render(String n,String id,String dt,Bitmap pic,float z,float x,float y){return renderAt(n,id,dt,pic,z,x,y,front.getWidth(),front.getHeight());}
    private Bitmap renderAt(String n,String id,String dt,Bitmap pic,float z,float x,float y,int width,int height){Bitmap b=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);Canvas base=new Canvas(b);base.drawBitmap(front,null,new Rect(0,0,width,height),new Paint(Paint.FILTER_BITMAP_FLAG));Canvas c=new Canvas(b);c.scale(b.getWidth()/728f,b.getHeight()/460f);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);if(pic!=null){RectF frame=new RectF(44,226,166,373);Path clip=new Path();clip.addRoundRect(frame,8,8,Path.Direction.CW);c.save();c.clipPath(clip);float factor=Math.max(frame.width()/pic.getWidth(),frame.height()/pic.getHeight())*Math.max(1,z);float w=pic.getWidth()*factor,h=pic.getHeight()*factor;float left=frame.left-(w-frame.width())*x,top=frame.top-(h-frame.height())*y;c.drawBitmap(pic,null,new RectF(left,top,left+w,top+h),p);c.restore();}
        fit(c,p,n.trim().isEmpty()?"MEMBER’S FULL NAME":n.trim().toUpperCase(Locale.ROOT),189,247,328,24,true);if(lifetime())fit(c,p,id.trim().isEmpty()?"KBKA-LM-0001":id.trim(),368,291,158,17,false);fit(c,p,dt.trim().isEmpty()?"DD/MM/YYYY":dt.trim(),368,lifetime()?317:299,158,17,false);return b;}
    private void fit(Canvas c,Paint p,String s,float x,float baseline,float max,float size,boolean bold){p.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));p.setColor(0xfff0f0f0);p.setTextSize(size);float w=p.measureText(s);if(w>max)p.setTextSize(size*max/w);c.drawText(s,x,baseline,p);}
    private String nextNumber(){int max=0;for(int i=0;i<records.length();i++){String s=records.optJSONObject(i).optString("number");if(s.toUpperCase(Locale.ROOT).matches("KBKA-LM-[0-9]{1,8}")){try{max=Math.max(max,Integer.parseInt(s.substring(8)));}catch(Exception ignored){}}}return String.format(Locale.US,"KBKA-LM-%04d",max+1);}
    private boolean validate(){if(name.getText().toString().trim().isEmpty()){name.setError("Enter member name");name.requestFocus();return false;}if(number.getText().toString().trim().isEmpty()){number.setError("Enter membership number");return false;}return true;}
    private JSONObject collect(boolean includePhoto)throws JSONException{JSONObject r=new JSONObject();r.put("id",recordId==null?UUID.randomUUID().toString():recordId);r.put("name",name.getText().toString().trim());r.put("number",number.getText().toString().trim());r.put("date",date.getText().toString());if(instructor())r.put("grade",grade);r.put("zoom",zoom);r.put("x",panX);r.put("y",panY);if(includePhoto&&photo!=null){ByteArrayOutputStream o=new ByteArrayOutputStream();photo.compress(Bitmap.CompressFormat.JPEG,95,o);r.put("photo",Base64.encodeToString(o.toByteArray(),Base64.NO_WRAP));}return r;}
    private AtomicFile store(){return new AtomicFile(new File(getFilesDir(),lifetime()?"members.json":category+"s.json"));}
    private void readRecords()throws Exception{AtomicFile f=store();if(f.getBaseFile().exists()||new File(f.getBaseFile()+".bak").exists())records=new JSONArray(new String(f.readFully(),java.nio.charset.StandardCharsets.UTF_8));}
    private void persist(JSONArray arr)throws IOException{AtomicFile f=store();FileOutputStream o=f.startWrite();try{o.write(arr.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));f.finishWrite(o);}catch(IOException ex){f.failWrite(o);throw ex;}records=arr;}
    private void saveMember(){if(!validate())return;try{JSONObject r=collect(true);JSONArray next=new JSONArray();boolean updated=false;for(int i=0;i<records.length();i++){JSONObject old=records.getJSONObject(i);if(!old.optString("id").equals(recordId)&&old.optString("number").equalsIgnoreCase(r.optString("number"))){number.setError("Number already belongs to another member");return;}if(old.optString("id").equals(recordId)){next.put(r);updated=true;}else next.put(old);}if(!updated)next.put(r);persist(next);recordId=r.getString("id");toast(lifetime()?"Member saved":"Card saved");}catch(Exception ex){error(ex);}}
    private void confirmNavigate(Runnable action){if(name==null||isList||name.getText().toString().trim().isEmpty()){action.run();return;}new AlertDialog.Builder(this).setTitle("Leave this card?").setMessage("Unsaved changes will be discarded. Save first if needed.").setPositiveButton("Leave",(d,w)->action.run()).setNegativeButton("Stay",null).show();}
    private void showList(){handler.removeCallbacks(updatePreview);screen=MEMBERS;isList=true;base(categoryTitle()+" • saved cards");add(root,button(lifetime()?"‹  Main menu":"‹  Instructors / Examiners",false,v->parentMenu()));space(root,10);buttons(root,button("New card",true,v->showEditor(null)),button("Back to editor",false,v->showEditor(null)));LinearLayout p=section(lifetime()?"Member directory":"Card directory");search=field(p,"Search",lifetime()?"Name or membership number":instructor()?"Name or grade":"Name");list=vertical();add(p,list);search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){populateList();}public void afterTextChanged(Editable e){}});populateList();space(root,14);LinearLayout backup=section("Backup & restore");buttons(backup,button("Export backup",false,v->backup()),button("Restore backup",false,v->restore()));add(backup,text("Backups include member photos. Store them securely.",12,MUTED,false));}
    private void populateList(){list.removeAllViews();String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);int found=0;for(int i=records.length()-1;i>=0;i--){JSONObject r=records.optJSONObject(i);if(r==null||!(r.optString("name")+" "+(lifetime()?r.optString("number"):instructor()?"Grade "+validGrade(r.optString("grade")):"Examiner")).toLowerCase(Locale.ROOT).contains(q))continue;found++;LinearLayout tile=vertical();tile.setPadding(dp(10),dp(10),dp(10),dp(6));tile.setBackground(bg(0xff15151b,12));add(tile,text(r.optString("name"),17,WHITE,true));add(tile,text((lifetime()?r.optString("number"):instructor()?"Grade "+validGrade(r.optString("grade")):"Examiner")+"  •  "+r.optString("date"),13,MUTED,false));space(tile,8);buttons(tile,button("Open / Edit",true,v->showEditor(r)),button("Delete",false,v->delete(r)));add(list,tile);space(list,8);}if(found==0)add(list,text("No members found",14,MUTED,false));}
    private void delete(JSONObject r){new AlertDialog.Builder(this).setTitle("Delete member?").setMessage(r.optString("name")+" will be removed from this device.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{try{JSONArray n=new JSONArray();for(int i=0;i<records.length();i++)if(!records.getJSONObject(i).optString("id").equals(r.optString("id")))n.put(records.getJSONObject(i));persist(n);populateList();}catch(Exception ex){error(ex);}}).show();}
    private byte[] rgb(Bitmap b){int w=b.getWidth(),h=b.getHeight();byte[] data=new byte[w*h*3];int[] row=new int[w];int k=0;for(int y=0;y<h;y++){b.getPixels(row,0,w,0,y,w,1);for(int v:row){data[k++]=(byte)(v>>16);data[k++]=(byte)(v>>8);data[k++]=(byte)v;}}return data;}
    private File exportPath(String name)throws IOException{File dir=new File(getCacheDir(),"exports");if(!dir.exists()&&!dir.mkdirs())throw new IOException("Cannot create export folder");return new File(dir,name);}
    private void export(String kind,boolean share){if(!validate())return;if(photo==null){new AlertDialog.Builder(this).setTitle("No member photo").setMessage("Export with the original placeholder photo?").setNegativeButton("Cancel",null).setPositiveButton("Export",(d,w)->startExport(kind,share)).show();}else startExport(kind,share);}
    private void startExport(String kind,boolean share){if(busy)return;String n=name.getText().toString(),id=number.getText().toString(),dt=date.getText().toString();Bitmap pic=photo;float z=zoom,x=panX,y=panY;String safe=(lifetime()?id:category+(instructor()?"_"+grade:"")+"_"+n+"_"+dt).replaceAll("[^a-zA-Z0-9_-]","_");busy=true;toast("Preparing card…");worker.execute(()->{try{Bitmap f=render(n,id,dt,pic,z,x,y);String ext=kind.equals("pdf")?"pdf":"png";File file=exportPath(safe+(kind.equals("pdf")?"":"_"+kind)+"."+ext);try(OutputStream o=new FileOutputStream(file)){if(kind.equals("pdf"))o.write(CardPdf.write(f.getWidth(),f.getHeight(),rgb(f),rgb(back)));else (kind.equals("front")?f:back).compress(Bitmap.CompressFormat.PNG,100,o);}f.recycle();runOnUiThread(()->{busy=false;deliver(file,kind.equals("pdf")?"application/pdf":"image/png",share);});}catch(Exception ex){runOnUiThread(()->{busy=false;error(ex);});}});}
    private void deliver(File file,String mime,boolean share){try{if(share){Uri uri=FileProvider.getUriForFile(this,getPackageName()+".files",file);Intent send=new Intent(Intent.ACTION_SEND);send.setType(mime);send.putExtra(Intent.EXTRA_STREAM,uri);send.setClipData(ClipData.newRawUri(file.getName(),uri));send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(send,"Share card"));}else{pendingFile=file;Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT);save.addCategory(Intent.CATEGORY_OPENABLE);save.setType(mime);save.putExtra(Intent.EXTRA_TITLE,file.getName());startActivityForResult(save,SAVE_FILE);}}catch(Exception ex){error(ex);}}
    private void backup(){try{File file=exportPath(lifetime()?"KBKA_members_backup.json":"KBKA_"+category+"s_backup.json");JSONObject b=new JSONObject();b.put("format",backupFormat());b.put("members",records);try(OutputStream o=new FileOutputStream(file)){o.write(b.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}deliver(file,"application/json",false);}catch(Exception ex){error(ex);}}
    private void restore(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");startActivityForResult(i,RESTORE);}
    private byte[] readAll(InputStream in,int limit)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] a=new byte[8192];int n;while((n=in.read(a))!=-1){if(b.size()+n>limit)throw new IOException("Backup too large");b.write(a,0,n);}return b.toByteArray();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();try{if(request==PICK_PHOTO){photo=readPhoto(uri);zoom=1;panX=.5f;panY=.5f;refreshPreview();adjustPhoto();}else if(request==SAVE_FILE&&pendingFile!=null){try(InputStream in=new FileInputStream(pendingFile);OutputStream out=getContentResolver().openOutputStream(uri,"w")){if(out==null)throw new IOException("Cannot open destination");byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}pendingFile=null;toast("File saved successfully");}else if(request==RESTORE){JSONObject obj;try(InputStream in=getContentResolver().openInputStream(uri)){obj=new JSONObject(new String(readAll(in,100*1024*1024),java.nio.charset.StandardCharsets.UTF_8));}if(!backupFormat().equals(obj.optString("format")))throw new IOException("Backup does not match this card category");JSONArray incoming=obj.getJSONArray("members");HashSet<String> ids=new HashSet<>(),nums=new HashSet<>();for(int i=0;i<incoming.length();i++){JSONObject r=incoming.getJSONObject(i);if((instructor()&&!r.optString("grade").matches("[ABC]"))||r.optString("id").isEmpty()||r.optString("name").isEmpty()||r.optString("number").isEmpty()||!ids.add(r.optString("id"))||!nums.add(r.optString("number").toLowerCase(Locale.ROOT)))throw new IOException("Invalid or duplicate member in backup");}new AlertDialog.Builder(this).setTitle("Replace local records?").setMessage("Restore "+incoming.length()+" members. This replaces all current records. Export a backup first if needed.").setNegativeButton("Cancel",null).setPositiveButton("Restore",(d,w)->{try{persist(incoming);populateList();toast("Backup restored");}catch(Exception ex){error(ex);}}).show();}}catch(Exception ex){error(ex);}}
    @Override public void onBackPressed(){if(busy){toast("Export in progress");return;}if(screen==MEMBERS)showEditor(null);else if(screen==EDITOR)confirmNavigate(()->parentMenu());else if(screen==INSTRUCTORS)showHome();else super.onBackPressed();}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void error(Exception ex){new AlertDialog.Builder(this).setTitle("Something went wrong").setMessage(ex.getMessage()==null?ex.toString():ex.getMessage()).setPositiveButton("OK",null).show();}
}
