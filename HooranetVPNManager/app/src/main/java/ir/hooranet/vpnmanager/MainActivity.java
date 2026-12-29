package ir.hooranet.vpnmanager;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int NAVY=Color.rgb(11,31,51);
    private static final int GOLD=Color.rgb(201,162,39);
    private static final int BG=Color.rgb(246,247,249);
    private static final int RED=Color.rgb(185,28,28);
    private static final int GREEN=Color.rgb(21,128,61);
    private static final int ORANGE=Color.rgb(194,65,12);
    private static final int REQ_EXPORT=401, REQ_IMPORT=402;

    private DbHelper db;
    private LinearLayout content;
    private EditText search;
    private int customerFilter=1;

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(NAVY);
        getWindow().setNavigationBarColor(NAVY);
        db=new DbHelper(this);
        ExpiryAlarmReceiver.runNow(this);
        if(android.os.Build.VERSION.SDK_INT>=33 &&
                checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},703);
        }
        showDashboard();
    }

    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==703 && grantResults.length>0 && grantResults[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)
            ExpiryAlarmReceiver.runNow(this);
    }
    private int dp(int v){ return (int)(v*getResources().getDisplayMetrics().density); }

    private TextView tv(String t,int sp,int color,boolean bold){
        TextView x=new TextView(this);
        x.setText(t);
        x.setTextSize(sp);
        x.setTextColor(color);
        if(bold)x.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        x.setGravity(Gravity.RIGHT);
        x.setPadding(dp(8),dp(7),dp(8),dp(7));
        return x;
    }

    private GradientDrawable bg(int color,int radius){
        GradientDrawable g=new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private Button btn(String t){
        Button b=new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(14);
        b.setBackground(bg(NAVY,12));
        b.setPadding(dp(8),0,dp(8),0);
        return b;
    }

    private EditText input(String hint){
        EditText e=new EditText(this);
        e.setHint(hint);
        e.setTextSize(15);
        e.setGravity(Gravity.RIGHT);
        e.setSingleLine(true);
        e.setPadding(dp(12),dp(10),dp(12),dp(10));
        e.setBackground(bg(Color.WHITE,10));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(52));
        p.setMargins(0,0,0,dp(9));
        e.setLayoutParams(p);
        return e;
    }

    private void shell(String title){
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout head=new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(18),dp(16),dp(18),dp(14));
        head.setBackgroundColor(NAVY);

        TextView brand=tv("HOORANET",22,GOLD,true);
        brand.setGravity(Gravity.CENTER);
        head.addView(brand,new LinearLayout.LayoutParams(-1,-2));

        TextView sub=tv("VPN Manager  •  "+title,14,Color.WHITE,false);
        sub.setGravity(Gravity.CENTER);
        head.addView(sub,new LinearLayout.LayoutParams(-1,-2));
        root.addView(head);

        content=new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14),dp(14),dp(14),dp(24));

        ScrollView sv=new ScrollView(this);
        sv.addView(content);
        root.addView(sv,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout nav=new LinearLayout(this);
        final int navLeft=dp(8), navTop=dp(7), navRight=dp(8), navBottom=dp(8);
        nav.setPadding(navLeft,navTop,navRight,navBottom);
        nav.setBackgroundColor(Color.WHITE);

        // Android 15 / Samsung One UI can draw the app under the system navigation bar.
        // Keep the bottom menu inside the safe area on both 3-button and gesture navigation.
        nav.setOnApplyWindowInsetsListener((v,insets)->{
            int bottomInset;
            if(android.os.Build.VERSION.SDK_INT>=30){
                bottomInset=insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
            }else{
                bottomInset=insets.getSystemWindowInsetBottom();
            }
            v.setPadding(navLeft,navTop,navRight,navBottom+bottomInset);
            return insets;
        });

        String[] n={"خانه","مشتریان","+ ثبت","بیشتر"};
        for(int i=0;i<n.length;i++){
            Button b=btn(n[i]);
            if(i==2)b.setBackground(bg(GOLD,12));
            final int k=i;
            b.setOnClickListener(v->{
                if(k==0)showDashboard();
                else if(k==1){customerFilter=1;showList("");}
                else if(k==2)showForm(null);
                else showMore();
            });
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);
            p.setMargins(dp(3),0,dp(3),0);
            nav.addView(b,p);
        }
        root.addView(nav);
        setContentView(root);
        nav.requestApplyInsets();
    }

    private void action(String label,int color,Runnable run){
        Button b=btn(label); b.setBackground(bg(color,12));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(54)); p.setMargins(0,0,0,dp(10));
        content.addView(b,p); b.setOnClickListener(v->run.run());
    }

    private void showDashboard(){
        ExpiryAlarmReceiver.runNow(this);
        shell("خانه");
        EditText q=input("جستجوی نام، موبایل یا Username");
        content.addView(q);
        q.setOnEditorActionListener((v,a,event)->{customerFilter=1;showList(q.getText().toString());return true;});
        action("+ ثبت اشتراک جدید",GOLD,()->showForm(null));
        action("تمدید اشتراک",GREEN,()->{customerFilter=1;showList("");search.requestFocus();});
        action("نزدیک به انقضا • "+db.count("archived=0 AND expiry_epoch<="+(System.currentTimeMillis()+7L*86400000L),null),NAVY,()->{customerFilter=2;showList("");});
        LinearLayout matches=new LinearLayout(this);matches.setOrientation(LinearLayout.VERTICAL);content.addView(matches,1);
        q.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void onTextChanged(CharSequence s,int a,int b,int c){customerFilter=1;if(s.toString().trim().isEmpty())matches.removeAllViews();else fillRows(matches,s.toString(),false);}public void afterTextChanged(Editable e){}});
    }

    private void showVersionLabel(){
        String version;
        try {
            version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
        } catch(android.content.pm.PackageManager.NameNotFoundException e) {
            version=null;
        }
        TextView label=tv(version==null?"نسخه برنامه: نامشخص":"نسخه برنامه: "+version,13,Color.DKGRAY,false);
        label.setGravity(Gravity.CENTER);
        label.setTextDirection(View.TEXT_DIRECTION_LTR);
        content.addView(label,new LinearLayout.LayoutParams(-1,-2));
    }

    private static final long MAX_MONTHLY=SubscriptionRules.MAX_MONTHLY;
    private long defaultCost(){return getPreferences(MODE_PRIVATE).getLong("default_cost",500000L);}
    private long saleRate(int index){return getPreferences(MODE_PRIVATE).getLong("sale_rate_"+index,index==0?700000L:1000000L);}
    private long requiredMonthly(EditText e){
        long value=requiredMoney(e);
        if(value>MAX_MONTHLY)throw new IllegalArgumentException("مبلغ ماهانه بیش از حد مجاز است");
        return value;
    }
    private void watch(EditText field,Runnable change){
        field.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int b,int c){}
            public void afterTextChanged(Editable e){change.run();}
        });
    }
    private void addField(LinearLayout parent,String label,EditText field){
        parent.addView(tv(label,13,NAVY,true)); parent.addView(field);
    }
    // Shared calculator for registration and renewal. Historical totals are loaded only by edit.
    private final class PricingPanel {
        final LinearLayout box=new LinearLayout(MainActivity.this);
        final EditText amount=moneyInput("جمع فروش (تومان)");
        final EditText cost=moneyInput("جمع خرید (تومان)");
        final EditText custom=moneyInput("فروش ماهانه دلخواه");
        final TextView profit=tv("سود: 0 تومان",16,GREEN,true);
        final TextView customLabel=tv("فروش ماهانه دلخواه (تومان)",13,NAVY,true);
        final Button[] rates=new Button[3];
        int months=1;
        int selected;
        PricingPanel(boolean existing){
            selected=existing?-1:Math.max(0,Math.min(2,getPreferences(MODE_PRIVATE).getInt("last_sale_rate",0)));
            box.setOrientation(LinearLayout.VERTICAL);
            box.addView(tv("تعرفه فروش ماهانه (تومان)",14,NAVY,true));
            LinearLayout row=new LinearLayout(MainActivity.this);
            for(int i=0;i<rates.length;i++){
                final int choice=i;
                rates[i]=btn(i==2?"دلخواه":money(saleRate(i)));
                rates[i].setTextSize(13);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(46),1);
                lp.setMargins(dp(2),0,dp(2),dp(6)); row.addView(rates[i],lp);
                rates[i].setOnClickListener(v->{selected=choice;refreshRate();recalculateSale();});
            }
            box.addView(row);
            custom.setText(String.valueOf(getPreferences(MODE_PRIVATE).getLong("last_custom_sale",saleRate(0))));
            box.addView(customLabel);box.addView(custom);
            addField(box,"جمع فروش قابل تغییر (تومان)",amount);
            addField(box,"جمع خرید قابل تغییر (تومان)",cost);
            profit.setBackground(bg(Color.WHITE,10)); box.addView(profit);
            watch(custom,()->{if(selected==2)recalculateSale();});
            watch(amount,this::updateProfit); watch(cost,this::updateProfit);
            refreshRate();
            if(!existing)recalculateTotals();
        }
        void refreshRate(){
            for(int i=0;i<rates.length;i++)rates[i].setBackground(bg(i==selected?GOLD:NAVY,12));
            customLabel.setVisibility(selected==2?View.VISIBLE:View.GONE);
            custom.setVisibility(selected==2?View.VISIBLE:View.GONE);
        }
        void setMonths(int value){
            months=value;
            if(selected<0){selected=0;refreshRate();}
            recalculateTotals();
        }
        void recalculateSale(){
            if(selected<0)return;
            long rate=selected==2?parseMoney(custom.getText().toString()):saleRate(selected);
            if((selected==2&&digits(custom.getText().toString()).isEmpty())||rate>MAX_MONTHLY){
                amount.setText(""); return;
            }
            amount.setText(String.valueOf(SubscriptionRules.total(rate,months)));
        }
        void recalculateTotals(){
            recalculateSale();
            long monthly=defaultCost();
            cost.setText(monthly>MAX_MONTHLY?"":String.valueOf(SubscriptionRules.total(monthly,months)));
        }
        void updateProfit(){
            long value=parseMoney(amount.getText().toString())-parseMoney(cost.getText().toString());
            profit.setText("سود: "+money(value)+" تومان");profit.setTextColor(value>=0?GREEN:RED);
        }
        void validate(){if(selected==2)requiredMonthly(custom);}
        void remember(){
            if(selected<0)return;
            SharedPreferences.Editor prefs=getPreferences(MODE_PRIVATE).edit().putInt("last_sale_rate",selected);
            if(selected==2){
                String raw=digits(custom.getText().toString());
                long rate=parseMoney(raw);
                if(!raw.isEmpty()&&rate<=MAX_MONTHLY)prefs.putLong("last_custom_sale",rate);
            }
            prefs.apply();
        }
    }
    private LinearLayout durationRow(int initial,java.util.function.IntConsumer onChange){
        LinearLayout row=new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int[] values={1,3,6};
        String[] labels={"۱ ماه","۳ ماه","۶ ماه"};
        Button[] buttons=new Button[3];
        for(int i=0;i<3;i++){
            final int m=values[i];
            Button button=btn(labels[i]);buttons[i]=button;
            button.setBackground(bg(m==initial?GOLD:NAVY,12));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(46),1);
            lp.setMargins(dp(3),0,dp(3),dp(6));row.addView(button,lp);
            button.setOnClickListener(v->{
                for(Button b:buttons)b.setBackground(bg(NAVY,12));
                button.setBackground(bg(GOLD,12));onChange.accept(m);
            });
        }
        return row;
    }
    private void showMore(){
        shell("بیشتر");
        action("گزارش مالی",NAVY,()->{int[] ym=PersianDateUtil.currentJalaliYearMonth();showFinancialReport(ym[0],ym[1]);});
        action("مشتریان ثابت",NAVY,()->showPermanentCustomers());
        action("بایگانی",NAVY,()->showArchive(""));
        action("پشتیبان‌گیری و بازیابی",NAVY,()->showBackup());
        action("تنظیمات",NAVY,()->showSettings());
        showVersionLabel();
    }
    private void showSettings(){
        shell("تنظیمات");
        EditText cost=moneyInput("خرید ماهانه"); cost.setText(String.valueOf(defaultCost()));
        EditText first=moneyInput("تعرفه اول"); first.setText(String.valueOf(saleRate(0)));
        EditText second=moneyInput("تعرفه دوم"); second.setText(String.valueOf(saleRate(1)));
        addField(content,"خرید ماهانه پیش‌فرض (تومان)",cost);
        addField(content,"فروش ماهانه • تعرفه اول (تومان)",first);
        addField(content,"فروش ماهانه • تعرفه دوم (تومان)",second);
        action("ذخیره",GOLD,()->{try{
            long c=requiredMonthly(cost),a=requiredMonthly(first),b=requiredMonthly(second);
            getPreferences(MODE_PRIVATE).edit().putLong("default_cost",c).putLong("sale_rate_0",a).putLong("sale_rate_1",b).apply();
            toast("ذخیره شد");showMore();
        }catch(Exception e){alert("خطا",e.getMessage());}});
        showVersionLabel();
    }

    private View card(String label,String value,int accent){
        LinearLayout c=new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        c.setPadding(dp(8),dp(8),dp(8),dp(8));
        c.setBackground(bg(Color.WHITE,14));
        c.setElevation(dp(2));

        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-1);
        p.setMargins(dp(5),dp(5),dp(5),dp(5));
        c.setLayoutParams(p);

        TextView v=tv(value,28,accent,true);
        v.setGravity(Gravity.CENTER);
        TextView l=tv(label,13,Color.DKGRAY,false);
        l.setGravity(Gravity.CENTER);
        c.addView(v);
        c.addView(l);
        return c;
    }

    private void showList(String q){
        ExpiryAlarmReceiver.runNow(this);
        shell("مشتریان");
        search=input("جستجوی نام، موبایل یا Username");
        search.setText(q); content.addView(search);
        Spinner filter=new Spinner(this);
        filter.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"همه (شامل بایگانی)","فهرست فعال","نزدیک به انقضا","بایگانی","بدهکار","مشتریان ثابت"}));
        styleSpinner(filter); filter.setSelection(customerFilter); content.addView(filter);
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); content.addView(box);
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int b,int c){fillRows(box,s.toString(),false);}
            public void afterTextChanged(Editable e){}
        });
        filter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(AdapterView<?> p){}
            public void onItemSelected(AdapterView<?> p,View v,int pos,long id){
                if(pos==5){customerFilter=1;showPermanentCustomers();return;}
                customerFilter=pos;fillRows(box,search.getText().toString(),false);
            }
        });
        fillRows(box,q,false);
    }

    private void showArchive(String q){
        ExpiryAlarmReceiver.runNow(this);
        shell("بایگانی مشتریان");
        Button back=btn("بازگشت به مشتریان فعال");
        back.setBackground(bg(GOLD,12));
        content.addView(back,new LinearLayout.LayoutParams(-1,dp(48)));
        back.setOnClickListener(v->{customerFilter=1;showList("");});
        EditText filter=input("جست‌وجو در بایگانی");
        filter.setText(q);
        content.addView(filter);
        LinearLayout rows=new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        content.addView(rows);
        fillArchiveRows(rows,q);
        filter.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int b,int c){fillArchiveRows(rows,s.toString());}
            public void afterTextChanged(Editable e){}
        });
    }
    private void fillArchiveRows(LinearLayout rows,String q){
        rows.removeAllViews();
        Cursor c=db.listArchived(q);
        int count=0;
        while(c.moveToNext()){
            count++;
            long id=c.getLong(c.getColumnIndexOrThrow("_id"));
            String name=c.getString(c.getColumnIndexOrThrow("name"));
            String user=c.getString(c.getColumnIndexOrThrow("username"));
            String expiry=c.getString(c.getColumnIndexOrThrow("expiry_jalali"));
            String phone=c.getString(c.getColumnIndexOrThrow("phone"));
            LinearLayout item=new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setPadding(dp(12),dp(10),dp(12),dp(10));
            item.setBackground(bg(Color.WHITE,12));
            item.addView(tv(name+" • "+user,15,NAVY,true));
            item.addView(tv("موبایل: "+(phone==null?"":phone)+" | انقضا: "+expiry,13,Color.DKGRAY,false));
            Button restore=btn("تمدید و بازگشت به فهرست فعال");
            restore.setBackground(bg(GREEN,10));
            item.addView(restore,new LinearLayout.LayoutParams(-1,dp(44)));
            restore.setOnClickListener(v->renewDialog(id,null));
            item.setOnClickListener(v->showDetail(id));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
            p.setMargins(0,0,0,dp(8));
            rows.addView(item,p);
        }
        c.close();
        if(count==0) rows.addView(tv("مشتری بایگانی‌شده‌ای وجود ندارد.",14,Color.GRAY,false));
    }
    private void addRows(String q,boolean followup){
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        content.addView(box);
        fillRows(box,q,followup);
    }

    private void fillRows(LinearLayout box,String q,boolean followup){
        box.removeAllViews();
        Cursor c=db.searchClients(q,followup?2:customerFilter);
        long now=System.currentTimeMillis();
        long limit=now+7L*86400000L;
        int shown=0;

        while(c.moveToNext()){
            long exp=c.getLong(c.getColumnIndexOrThrow("expiry_epoch"));
            if(followup && exp>limit) continue;

            shown++;
            long id=c.getLong(c.getColumnIndexOrThrow("_id"));
            String name=c.getString(c.getColumnIndexOrThrow("name"));
            String user=c.getString(c.getColumnIndexOrThrow("username"));
            String expiry=c.getString(c.getColumnIndexOrThrow("expiry_jalali"));
            String server=c.getString(c.getColumnIndexOrThrow("server_name"));
            int d=PersianDateUtil.daysRemaining(exp);
            int color=d<0?RED:(d<=7?ORANGE:GREEN);

            LinearLayout row=new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(13),dp(11),dp(13),dp(11));
            row.setBackground(bg(Color.WHITE,12));
            row.setElevation(dp(1));

            TextView a=tv(name+"   •   "+user,16,NAVY,true);
            TextView b=tv((server==null||server.isEmpty()?"بدون نام سرور":server)+"   |   انقضا: "+expiry,13,Color.DKGRAY,false);
            TextView st=tv(d<0?"منقضی شده "+Math.abs(d)+" روز قبل":(d==0?"امروز منقضی می‌شود":d+" روز مانده"),13,color,true);

            row.addView(a);
            row.addView(b);
            row.addView(st);
            if(c.getInt(c.getColumnIndexOrThrow("archived"))==1) row.addView(tv("بایگانی",12,RED,true));
            Button renew=btn("تمدید سریع"); renew.setBackground(bg(GREEN,10));
            row.addView(renew,new LinearLayout.LayoutParams(-1,dp(44)));
            renew.setOnClickListener(v->renewDialog(id,null));
            row.setOnClickListener(v->showDetail(id));

            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
            p.setMargins(0,0,0,dp(9));
            box.addView(row,p);
        }

        c.close();

        if(shown==0){
            TextView x=tv("موردی برای نمایش نیست.",15,Color.GRAY,false);
            x.setGravity(Gravity.CENTER);
            x.setPadding(0,dp(30),0,dp(30));
            box.addView(x);
        }
    }

    private void showForm(Long id){
        shell(id==null?"ثبت اشتراک":"ویرایش اشتراک");

        EditText name=input("نام مشتری *");
        EditText phone=input("شماره موبایل");
        EditText username=input("Username *");
        username.setTextDirection(View.TEXT_DIRECTION_LTR);
        EditText password=passwordInput("Password");
        EditText server=input("نام سرور / لوکیشن");
        EditText start=input("تاریخ شروع شمسی - مثال 1405/07/01");
        EditText expiry=input("تاریخ انقضا شمسی");
        PricingPanel pricing=new PricingPanel(id!=null);
        EditText amount=pricing.amount, purchaseCost=pricing.cost;
        EditText notes=input("توضیحات");

        Button choosePermanent=btn("انتخاب مشتری ثابت");
        choosePermanent.setBackground(bg(GOLD,12));

        CheckBox rememberPermanent=new CheckBox(this);
        rememberPermanent.setText("ذخیره نام و موبایل در مشتریان ثابت");
        rememberPermanent.setTextSize(14);
        rememberPermanent.setTextColor(NAVY);
        rememberPermanent.setGravity(Gravity.RIGHT);
        rememberPermanent.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        rememberPermanent.setPadding(dp(6),dp(5),dp(6),dp(8));

        choosePermanent.setOnClickListener(v->choosePermanentCustomer(name,phone));

        start.setText(PersianDateUtil.today());
        setExpiryFromMonths(start,expiry,1);

        TextView durationTitle=tv("مدت اشتراک",14,NAVY,true);
        final int[] selectedMonths={1};
        if(id!=null){
            try(Cursor c=db.getClient(id)){
                if(c.moveToFirst()){
                    long oldStart=c.getLong(c.getColumnIndexOrThrow("start_epoch"));
                    long oldExpiry=c.getLong(c.getColumnIndexOrThrow("expiry_epoch"));
                    for(int m:new int[]{1,3,6})
                        if(PersianDateUtil.format(PersianDateUtil.addMonths(oldStart,m)).equals(PersianDateUtil.format(oldExpiry)))selectedMonths[0]=m;
                }
            }
        }
        pricing.months=selectedMonths[0];
        LinearLayout durationRow=durationRow(id==null?1:0,m->{
            selectedMonths[0]=m;setExpiryFromMonths(start,expiry,m);pricing.setMonths(m);
        });
        start.setOnFocusChangeListener((v,focus)->{if(!focus&&id==null)setExpiryFromMonths(start,expiry,selectedMonths[0]);});

        Spinner type=new Spinner(this);
        type.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,
                new String[]{"WireGuard","L2TP/IPsec","OpenVPN","V2Ray/Xray","SSTP","سایر"}));

        Spinner paid=new Spinner(this);
        paid.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,
                new String[]{"پرداخت شده","پرداخت نشده"}));

        styleSpinner(type);
        styleSpinner(paid);

        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(50));
        cp.setMargins(0,0,0,dp(10));
        content.addView(choosePermanent,cp);
        content.addView(name);
        content.addView(phone);
        content.addView(username);
        content.addView(password);
        content.addView(durationTitle);
        content.addView(durationRow);
        content.addView(pricing.box);
        content.addView(paid);
        LinearLayout extra=new LinearLayout(this); extra.setOrientation(LinearLayout.VERTICAL);
        Button more=btn("اطلاعات تکمیلی و تاریخ‌ها"); content.addView(more);
        rememberPermanent.setChecked(id==null);
        extra.addView(rememberPermanent); extra.addView(type); extra.addView(server); extra.addView(start); extra.addView(expiry); extra.addView(notes);
        extra.setVisibility(View.GONE); content.addView(extra);
        more.setOnClickListener(v->extra.setVisibility(extra.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));

        if(id!=null){
            Cursor c=db.getClient(id);
            if(c.moveToFirst()){
                name.setText(c.getString(c.getColumnIndexOrThrow("name")));
                phone.setText(c.getString(c.getColumnIndexOrThrow("phone")));
                username.setText(c.getString(c.getColumnIndexOrThrow("username")));
                try{password.setText(Vault.open(c.getString(c.getColumnIndexOrThrow("password_enc"))));}catch(Exception e){c.close();alert("خطا","رمز ذخیره‌شده قابل خواندن نیست");showList("");return;}
                server.setText(c.getString(c.getColumnIndexOrThrow("server_name")));
                start.setText(c.getString(c.getColumnIndexOrThrow("start_jalali")));
                expiry.setText(c.getString(c.getColumnIndexOrThrow("expiry_jalali")));
                amount.setText(String.valueOf(c.getLong(c.getColumnIndexOrThrow("amount"))));
                purchaseCost.setText(String.valueOf(c.getLong(c.getColumnIndexOrThrow("purchase_cost"))));
                notes.setText(c.getString(c.getColumnIndexOrThrow("notes")));
                setSpinner(type,c.getString(c.getColumnIndexOrThrow("vpn_type")));
                paid.setSelection(c.getInt(c.getColumnIndexOrThrow("paid"))==1?0:1);
            }
            c.close();
        }

        Button save=btn(id==null?"ذخیره مشتری و اشتراک":"ذخیره تغییرات");
        save.setBackground(bg(GOLD,12));
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,dp(52));
        sp.setMargins(0,dp(8),0,dp(15));
        content.addView(save,sp);

        save.setOnClickListener(v->{
            try{
                if(name.getText().toString().trim().isEmpty()||username.getText().toString().trim().isEmpty())
                    throw new Exception("نام مشتری و Username اجباری است");

                long s=PersianDateUtil.parse(start.getText().toString());
                long e=PersianDateUtil.parse(expiry.getText().toString());

                if(e<s)throw new Exception("تاریخ انقضا باید بعد از شروع باشد");

                pricing.validate();
                long money=requiredMoney(amount);
                long cost=requiredMoney(purchaseCost);

                db.saveClient(
                        id,
                        name.getText().toString(),
                        phone.getText().toString(),
                        username.getText().toString(),
                        password.getText().toString(),
                        String.valueOf(type.getSelectedItem()),
                        server.getText().toString(),
                        PersianDateUtil.format(s),
                        PersianDateUtil.format(e),
                        s,e,money,cost,
                        paid.getSelectedItemPosition()==0,
                        notes.getText().toString()
                );

                if(rememberPermanent.isChecked()){
                    db.savePermanentCustomer(null,name.getText().toString(),phone.getText().toString());
                }

                if(id==null)pricing.remember();
                customerFilter=1;
                toast(rememberPermanent.isChecked()?"اشتراک و مشتری ثابت ذخیره شد":"ذخیره شد");
                showList("");
            }catch(Exception ex){
                alert("خطا",ex.getMessage());
            }
        });
    }

    private void setExpiryFromMonths(EditText start, EditText expiry, int months){
        try{
            long s=PersianDateUtil.parse(start.getText().toString());
            expiry.setText(PersianDateUtil.format(PersianDateUtil.addMonths(s,months)));
        }catch(Exception e){
            alert("تاریخ شروع", "ابتدا تاریخ شروع را به شکل 1405/07/01 وارد کن.");
        }
    }

    private void styleSpinner(Spinner s){
        s.setBackground(bg(Color.WHITE,10));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(52));
        p.setMargins(0,0,0,dp(9));
        s.setLayoutParams(p);
    }

    private void setSpinner(Spinner s,String value){
        for(int i=0;i<s.getCount();i++){
            if(String.valueOf(s.getItemAtPosition(i)).equals(value)){
                s.setSelection(i);
                break;
            }
        }
    }

    private void showDetail(long id){
        Cursor c=db.getClient(id);
        if(!c.moveToFirst()){
            c.close();
            return;
        }

        String name=c.getString(c.getColumnIndexOrThrow("name"));
        String phone=c.getString(c.getColumnIndexOrThrow("phone"));
        String user=c.getString(c.getColumnIndexOrThrow("username"));
        String enc=c.getString(c.getColumnIndexOrThrow("password_enc"));
        String type=c.getString(c.getColumnIndexOrThrow("vpn_type"));
        String server=c.getString(c.getColumnIndexOrThrow("server_name"));
        String start=c.getString(c.getColumnIndexOrThrow("start_jalali"));
        String expiry=c.getString(c.getColumnIndexOrThrow("expiry_jalali"));
        String notes=c.getString(c.getColumnIndexOrThrow("notes"));
        long amount=c.getLong(c.getColumnIndexOrThrow("amount"));
        long purchaseCost=c.getLong(c.getColumnIndexOrThrow("purchase_cost"));
        long profit=amount-purchaseCost;
        long expEpoch=c.getLong(c.getColumnIndexOrThrow("expiry_epoch"));
        boolean paid=c.getInt(c.getColumnIndexOrThrow("paid"))==1;
        c.close();

        int days=PersianDateUtil.daysRemaining(expEpoch);
        int renews=db.renewalCount(id);

        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18),dp(4),dp(18),dp(4));
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        String[] lines={
                "نام: "+name,
                "موبایل: "+phone,
                "Username: "+user,
                "نوع: "+type,
                "سرور: "+server,
                "شروع: "+start,
                "انقضا: "+expiry,
                "مانده: "+(days<0?"منقضی":days+" روز"),
                "مبلغ فروش: "+money(amount)+" تومان",
                "قیمت خرید: "+money(purchaseCost)+" تومان",
                "سود: "+money(profit)+" تومان",
                "پرداخت: "+(paid?"شده":"نشده"),
                "تعداد تمدید: "+renews,
                "توضیحات: "+notes
        };

        for(String s:lines){
            box.addView(tv(s,14,NAVY,s.startsWith("نام:")||s.startsWith("Username:")));
        }

        Button copy=btn("کپی Username"); box.addView(copy); copy.setOnClickListener(v->copyValue("Username",user));
        Button reveal=btn("نمایش / کپی Password"); box.addView(reveal);
        reveal.setOnClickListener(v->{try{String p=Vault.open(enc);if(p.isEmpty()){toast("رمزی ثبت نشده");return;}new AlertDialog.Builder(this).setTitle("Password").setMessage(p).setPositiveButton("کپی",(a,b)->copyValue("Password",p)).setNegativeButton("بستن",null).show();}catch(Exception e){alert("خطا","رمز قابل خواندن نیست");}});
        Button history=btn("تاریخچه تمدیدها"); box.addView(history); history.setOnClickListener(v->showHistory(id));
        ScrollView scroll=new ScrollView(this); scroll.addView(box);
        AlertDialog d=new AlertDialog.Builder(this)
                .setTitle("جزئیات اشتراک")
                .setView(scroll)
                .setPositiveButton("تمدید",null)
                .setNeutralButton("ویرایش",null)
                .setNegativeButton("بستن",null)
                .create();

        d.setOnShowListener(x->{
            d.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(GREEN);
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->renewDialog(id,d));
            d.getButton(AlertDialog.BUTTON_NEUTRAL).setTextColor(GOLD);
            d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{
                d.dismiss();
                showForm(id);
            });
        });

        d.show();

        box.setOnLongClickListener(v->{
            new AlertDialog.Builder(this)
                    .setTitle("حذف مشتری")
                    .setMessage("این مشتری و سابقه تمدید او حذف شود؟")
                    .setPositiveButton("حذف",(a,b)->{
                        db.deleteClient(id);
                        d.dismiss();
                        showList("");
                    })
                    .setNegativeButton("انصراف",null)
                    .show();
            return true;
        });
    }

    private void copyValue(String label,String value){
        android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        ClipData clip=ClipData.newPlainText(label,value);
        if(android.os.Build.VERSION.SDK_INT>=24 && label.equals("Password")){
            android.os.PersistableBundle extras=new android.os.PersistableBundle();
            extras.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(extras);
        }
        cm.setPrimaryClip(clip);toast("کپی شد");
    }
    private void showHistory(long id){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
        try(Cursor c=db.renewalHistory(id)){
            while(c.moveToNext()){
                String old=c.getString(c.getColumnIndexOrThrow("old_username"));
                String next=c.getString(c.getColumnIndexOrThrow("new_username"));
                box.addView(tv((old==null?"تمدید قدیمی":old+" → "+next)+"\nانقضا: "+c.getString(c.getColumnIndexOrThrow("new_expiry_jalali"))+
                    "\nفروش: "+money(c.getLong(c.getColumnIndexOrThrow("amount")))+" | خرید: "+money(c.getLong(c.getColumnIndexOrThrow("purchase_cost")))+
                    " | "+(c.getInt(c.getColumnIndexOrThrow("paid"))==1?"پرداخت شده":"بدهکار"),14,NAVY,false));
            }
        }
        if(box.getChildCount()==0)box.addView(tv("هنوز تمدیدی ثبت نشده",14,Color.GRAY,false));
        ScrollView scroll=new ScrollView(this);scroll.addView(box);
        new AlertDialog.Builder(this).setTitle("تاریخچه تمدیدها").setView(scroll).setPositiveButton("بستن",null).show();
    }

    private void renewDialog(long id,Dialog parent){
        if(parent!=null)parent.dismiss();
        String name;
        try(Cursor c=db.getClient(id)){if(!c.moveToFirst())return;name=c.getString(c.getColumnIndexOrThrow("name"));}
        shell("تمدید سریع");
        content.addView(tv(name,20,NAVY,true));
        CheckBox replace=new CheckBox(this);replace.setText("اکانت جدید");replace.setChecked(true);content.addView(replace);
        LinearLayout credentials=new LinearLayout(this);credentials.setOrientation(LinearLayout.VERTICAL);content.addView(credentials);
        EditText user=input("Username جدید");user.setTextDirection(View.TEXT_DIRECTION_LTR);
        EditText password=passwordInput("Password جدید");
        credentials.addView(user);credentials.addView(password);
        PricingPanel pricing=new PricingPanel(false);
        EditText amount=pricing.amount,cost=pricing.cost;
        final int[] months={1};
        EditText start=input("تاریخ شروع شمسی");start.setText(PersianDateUtil.today());
        EditText expiry=input("تاریخ انقضا");setExpiryFromMonths(start,expiry,1);
        content.addView(tv("مدت اشتراک",14,NAVY,true));
        content.addView(durationRow(1,m->{months[0]=m;setExpiryFromMonths(start,expiry,m);pricing.setMonths(m);}));
        content.addView(pricing.box);
        CheckBox paid=new CheckBox(this);paid.setText("پرداخت شده");paid.setChecked(true);content.addView(paid);
        LinearLayout dates=new LinearLayout(this);dates.setOrientation(LinearLayout.VERTICAL);dates.setVisibility(View.GONE);
        dates.addView(start);dates.addView(expiry);
        Button dateButton=btn("تغییر تاریخ‌ها (اختیاری)");content.addView(dateButton);content.addView(dates);
        dateButton.setOnClickListener(v->dates.setVisibility(dates.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
        replace.setOnCheckedChangeListener((v,on)->{credentials.setVisibility(on?View.VISIBLE:View.GONE);dateButton.setVisibility(on?View.VISIBLE:View.GONE);dates.setVisibility(View.GONE);});
        start.setOnFocusChangeListener((v,focus)->{if(!focus)setExpiryFromMonths(start,expiry,months[0]);});
        action("ثبت تمدید",GOLD,()->{
            try{
                long s=0,e=0;
                if(replace.isChecked()){s=PersianDateUtil.parse(start.getText().toString());e=PersianDateUtil.parse(expiry.getText().toString());}
                pricing.validate();
                db.renew(id,months[0],requiredMoney(amount),requiredMoney(cost),paid.isChecked(),replace.isChecked(),user.getText().toString(),password.getText().toString(),s,e);
                pricing.remember();
                toast("تمدید ثبت شد");customerFilter=1;showList("");
            }catch(Exception ex){alert("خطا",ex.getMessage());}
        });
    }

    private void choosePermanentCustomer(EditText name, EditText phone){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(16),dp(8),dp(16),0);
        EditText q=input("جستجوی نام یا موبایل");box.addView(q);
        ListView list=new ListView(this);box.addView(list,new LinearLayout.LayoutParams(-1,dp(300)));
        java.util.ArrayList<Long> ids=new java.util.ArrayList<>();
        java.util.ArrayList<String> labels=new java.util.ArrayList<>();
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,labels);list.setAdapter(adapter);
        Runnable refresh=()->{
            ids.clear();labels.clear();
            String term=q.getText().toString().trim();
            try(Cursor c=db.listPermanentCustomers()){
                while(c.moveToNext()){
                    String n=c.getString(c.getColumnIndexOrThrow("name")),p=c.getString(c.getColumnIndexOrThrow("phone"));
                    if(!n.contains(term)&&!(p!=null&&p.contains(term)))continue;
                    ids.add(c.getLong(c.getColumnIndexOrThrow("_id")));labels.add(n+(p==null||p.isEmpty()?"":" • "+p));
                }
            }
            adapter.notifyDataSetChanged();
        };
        q.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void onTextChanged(CharSequence s,int a,int b,int c){refresh.run();}public void afterTextChanged(Editable e){}});
        AlertDialog d=new AlertDialog.Builder(this).setTitle("انتخاب مشتری ثابت").setView(box).setNegativeButton("بستن",null).create();
        list.setOnItemClickListener((a,v,pos,id)->{
            try(Cursor c=db.getPermanentCustomer(ids.get(pos))){if(c.moveToFirst()){name.setText(c.getString(c.getColumnIndexOrThrow("name")));phone.setText(c.getString(c.getColumnIndexOrThrow("phone")));}}
            d.dismiss();
        });refresh.run();d.show();
    }

    private void showPermanentCustomers(){
        shell("مشتریان ثابت");

        Button add=btn("+ افزودن مشتری ثابت");
        add.setBackground(bg(GOLD,12));
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-1,dp(50));
        ap.setMargins(0,0,0,dp(12));
        content.addView(add,ap);
        add.setOnClickListener(v->permanentCustomerDialog(null));

        EditText query=input("جستجوی مشتری ثابت"); content.addView(query);
        LinearLayout results=new LinearLayout(this);results.setOrientation(LinearLayout.VERTICAL);content.addView(results);
        query.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void onTextChanged(CharSequence s,int a,int b,int c){fillPermanent(results,s.toString());}public void afterTextChanged(Editable e){}});
        fillPermanent(results,"");
    }
    private void fillPermanent(LinearLayout results,String query){
        results.removeAllViews();
        Cursor c=db.listPermanentCustomers();
        int count=0;
        while(c.moveToNext()){
            long id=c.getLong(c.getColumnIndexOrThrow("_id"));
            String name=c.getString(c.getColumnIndexOrThrow("name"));
            String phone=c.getString(c.getColumnIndexOrThrow("phone"));
            if(!name.contains(query)&&!(phone!=null&&phone.contains(query)))continue;
            count++;
            LinearLayout row=new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(13),dp(11),dp(13),dp(11));
            row.setBackground(bg(Color.WHITE,12));
            row.setElevation(dp(1));

            row.addView(tv(name,16,NAVY,true));
            row.addView(tv((phone==null||phone.trim().isEmpty())?"بدون شماره موبایل":phone,13,Color.DKGRAY,false));

            row.setOnClickListener(v->permanentCustomerDialog(id));
            row.setOnLongClickListener(v->{
                new AlertDialog.Builder(this)
                        .setTitle("حذف مشتری ثابت")
                        .setMessage("«"+name+"» از دفترچه مشتریان ثابت حذف شود؟\nاشتراک‌های ثبت‌شده او حذف نمی‌شوند.")
                        .setPositiveButton("حذف",(a,b)->{
                            db.deletePermanentCustomer(id);
                            showPermanentCustomers();
                        })
                        .setNegativeButton("انصراف",null)
                        .show();
                return true;
            });

            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);
            rp.setMargins(0,0,0,dp(9));
            results.addView(row,rp);
        }
        c.close();

        if(count==0){
            TextView empty=tv("هنوز مشتری ثابتی ثبت نشده است.\nنام و موبایل مشتریان همیشگی را اینجا نگه دار.",15,Color.GRAY,false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(12),dp(35),dp(12),dp(35));
            results.addView(empty);
        }
    }

    private void permanentCustomerDialog(Long id){
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20),dp(5),dp(20),0);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        EditText name=input("نام مشتری *");
        EditText phone=input("شماره موبایل");
        box.addView(name);
        box.addView(phone);

        if(id!=null){
            Cursor c=db.getPermanentCustomer(id);
            if(c.moveToFirst()){
                name.setText(c.getString(c.getColumnIndexOrThrow("name")));
                phone.setText(c.getString(c.getColumnIndexOrThrow("phone")));
            }
            c.close();
        }

        AlertDialog dialog=new AlertDialog.Builder(this)
                .setTitle(id==null?"افزودن مشتری ثابت":"ویرایش مشتری ثابت")
                .setView(box)
                .setPositiveButton("ذخیره",null)
                .setNegativeButton("انصراف",null)
                .create();

        dialog.setOnShowListener(x->{
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                try{
                    db.savePermanentCustomer(id,name.getText().toString(),phone.getText().toString());
                    dialog.dismiss();
                    toast("مشتری ثابت ذخیره شد");
                    showPermanentCustomers();
                }catch(Exception e){
                    alert("خطا",e.getMessage());
                }
            });
        });
        dialog.show();
    }

    private void showFinancialReport(int year,int month){
        shell("گزارش مالی ماهانه");

        long from=PersianDateUtil.monthStart(year,month);
        int[] next=PersianDateUtil.shiftMonth(year,month,1);
        long to=PersianDateUtil.monthStart(next[0],next[1]);

        long revenue=db.monthlyRevenue(from,to);
        long purchase=db.monthlyPurchase(from,to);
        long profit=db.monthlyProfit(from,to);
        long unpaid=db.monthlyUnpaid(from,to);
        int salesCount=db.monthlySalesCount(from,to);
        int renewalCount=db.monthlyRenewalCount(from,to);
        double margin=revenue>0?(profit*100.0/revenue):0.0;

        LinearLayout monthNav=new LinearLayout(this);
        monthNav.setOrientation(LinearLayout.HORIZONTAL);
        monthNav.setGravity(Gravity.CENTER_VERTICAL);
        monthNav.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        Button prev=btn("ماه قبل");
        Button nextBtn=btn("ماه بعد");
        TextView title=tv(PersianDateUtil.monthTitle(year,month),18,NAVY,true);
        title.setGravity(Gravity.CENTER);

        int[] p=PersianDateUtil.shiftMonth(year,month,-1);
        int[] n=PersianDateUtil.shiftMonth(year,month,1);
        prev.setOnClickListener(v->showFinancialReport(p[0],p[1]));
        nextBtn.setOnClickListener(v->showFinancialReport(n[0],n[1]));

        LinearLayout.LayoutParams navBtn=new LinearLayout.LayoutParams(0,dp(46),1);
        navBtn.setMargins(dp(3),0,dp(3),0);
        monthNav.addView(nextBtn,navBtn);
        monthNav.addView(title,new LinearLayout.LayoutParams(0,dp(46),1.4f));
        monthNav.addView(prev,navBtn);
        content.addView(monthNav);

        Button current=btn("ماه جاری");
        current.setBackground(bg(GOLD,12));
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(44));
        cp.setMargins(0,dp(8),0,dp(12));
        content.addView(current,cp);
        current.setOnClickListener(v->{
            int[] ym=PersianDateUtil.currentJalaliYearMonth();
            showFinancialReport(ym[0],ym[1]);
        });

        LinearLayout financialBox=new LinearLayout(this);
        financialBox.setOrientation(LinearLayout.VERTICAL);
        financialBox.setBackground(bg(Color.WHITE,14));
        financialBox.setPadding(dp(14),dp(12),dp(14),dp(12));
        financialBox.setElevation(dp(2));

        financialBox.addView(tv("فروش ماه:  "+money(revenue)+" تومان",16,NAVY,true));
        financialBox.addView(tv("خرید ماه:  "+money(purchase)+" تومان",15,Color.DKGRAY,false));
        financialBox.addView(tv("سود ماه:  "+money(profit)+" تومان",18,profit>=0?GREEN:RED,true));
        financialBox.addView(tv("حاشیه سود:  "+String.format(Locale.US,"%.1f",margin)+"٪",15,profit>=0?GREEN:RED,true));
        financialBox.addView(tv("پرداخت‌نشده:  "+money(unpaid)+" تومان",15,unpaid>0?RED:GREEN,true));

        LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,-2);
        fp.setMargins(0,0,0,dp(12));
        content.addView(financialBox,fp);

        LinearLayout counts=new LinearLayout(this);
        counts.setOrientation(LinearLayout.HORIZONTAL);
        counts.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        counts.addView(card("فروش جدید",String.valueOf(salesCount),NAVY),new LinearLayout.LayoutParams(0,dp(105),1));
        counts.addView(card("تمدید",String.valueOf(renewalCount),GOLD),new LinearLayout.LayoutParams(0,dp(105),1));
        content.addView(counts);

        TextView debtTitle=tv("بدهکارهای این ماه",17,NAVY,true);
        LinearLayout.LayoutParams dtp=new LinearLayout.LayoutParams(-1,-2);
        dtp.setMargins(0,dp(14),0,dp(6));
        content.addView(debtTitle,dtp);

        Cursor debtors=db.monthlyDebtors(from,to);
        int debtorRows=0;
        while(debtors.moveToNext()){
            debtorRows++;
            long clientId=debtors.getLong(debtors.getColumnIndexOrThrow("client_id"));
            String debtorName=debtors.getString(debtors.getColumnIndexOrThrow("name"));
            String debtorUser=debtors.getString(debtors.getColumnIndexOrThrow("username"));
            String debtType=debtors.getString(debtors.getColumnIndexOrThrow("debt_type"));
            long debtAmount=debtors.getLong(debtors.getColumnIndexOrThrow("amount"));

            LinearLayout row=new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(13),dp(10),dp(13),dp(10));
            row.setBackground(bg(Color.WHITE,12));
            row.setElevation(dp(1));

            row.addView(tv(debtorName+"   •   "+debtorUser,15,NAVY,true));
            row.addView(tv(debtType+"   |   "+money(debtAmount)+" تومان پرداخت‌نشده",13,RED,true));
            row.setOnClickListener(v->showDetail(clientId));

            LinearLayout.LayoutParams drp=new LinearLayout.LayoutParams(-1,-2);
            drp.setMargins(0,0,0,dp(8));
            content.addView(row,drp);
        }
        debtors.close();

        if(debtorRows==0){
            TextView noDebt=tv("برای این ماه مبلغ پرداخت‌نشده‌ای ثبت نشده است.",14,GREEN,true);
            noDebt.setBackground(bg(Color.WHITE,12));
            noDebt.setGravity(Gravity.CENTER);
            noDebt.setPadding(dp(12),dp(14),dp(12),dp(14));
            content.addView(noDebt);
        }

        TextView note=tv("گزارش بر اساس تاریخ ثبت فروش و تمدید محاسبه می‌شود. برای رکوردهای قدیمی که قیمت خرید وارد نشده، قیمت خرید صفر در نظر گرفته می‌شود.",13,Color.GRAY,false);
        note.setBackground(bg(Color.WHITE,12));
        note.setPadding(dp(12),dp(12),dp(12),dp(12));
        LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,-2);
        np.setMargins(0,dp(12),0,dp(10));
        content.addView(note,np);
    }

    private void showBackup(){
        shell("پشتیبان‌گیری");

        TextView info=tv("اطلاعات اشتراک‌ها و مشتریان ثابت داخل گوشی ذخیره می‌شود. فایل پشتیبان جدید با رمز انتخابی شما رمزگذاری می‌شود. رمز پشتیبان را در جای امن نگه دار؛ بدون آن بازیابی ممکن نیست.",15,NAVY,false);
        info.setBackground(bg(Color.WHITE,12));
        info.setPadding(dp(14),dp(14),dp(14),dp(14));
        content.addView(info);

        Button ex=btn("خروجی پشتیبان JSON");
        Button im=btn("بازیابی از فایل JSON");
        ex.setBackground(bg(GOLD,12));

        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(52));
        p.setMargins(0,dp(14),0,dp(10));
        content.addView(ex,p);
        content.addView(im,new LinearLayout.LayoutParams(-1,dp(52)));

        ex.setOnClickListener(v->{
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE,"HooranetVPN_Backup_"+PersianDateUtil.today().replace('/','-')+".json");
            startActivityForResult(i,REQ_EXPORT);
        });

        im.setOnClickListener(v->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            startActivityForResult(i,REQ_IMPORT);
        });
    }

    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);

        if(result!=RESULT_OK||data==null||data.getData()==null)return;

        Uri uri=data.getData();

        try{
            if(request==REQ_EXPORT){
                askBackupPassword(true,pass->{String json=Vault.encryptBackup(db.exportJson(),pass);try(OutputStream os=getContentResolver().openOutputStream(uri,"wt")){if(os==null)throw new IOException("فایل باز نشد");os.write(json.getBytes(StandardCharsets.UTF_8));}toast("پشتیبان رمزگذاری‌شده ذخیره شد");});
            } else if(request==REQ_IMPORT){
                StringBuilder sb=new StringBuilder();
                try(BufferedReader br=new BufferedReader(new InputStreamReader(
                        getContentResolver().openInputStream(uri),StandardCharsets.UTF_8))){
                    String line;
                    while((line=br.readLine())!=null)sb.append(line).append('\n');
                }

                final String payload=sb.toString();

                if(Vault.encrypted(payload))askBackupPassword(false,pass->confirmRestore(Vault.decryptBackup(payload,pass)));
                else confirmRestore(payload);
            }
        } catch(Exception e){
            alert("خطا",e.getMessage());
        }
    }

    private interface PasswordAction{void run(String pass)throws Exception;}
    private void askBackupPassword(boolean creating,PasswordAction action){
        EditText p=passwordInput("رمز فایل پشتیبان");
        EditText confirm=passwordInput("تکرار رمز");
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(16),dp(8),dp(16),0);box.addView(p);if(creating)box.addView(confirm);
        AlertDialog d=new AlertDialog.Builder(this).setTitle(creating?"انتخاب رمز پشتیبان":"رمز پشتیبان").setView(box).setPositiveButton("ادامه",null).setNegativeButton("انصراف",null).create();
        d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
            String pass=p.getText().toString();
            if(pass.isEmpty()||(creating&&pass.length()<8)){p.setError("حداقل ۸ کاراکتر");return;}
            if(creating&&!pass.equals(confirm.getText().toString())){confirm.setError("رمزها یکسان نیستند");return;}
            try{action.run(pass);d.dismiss();}catch(Exception e){alert("خطا","رمز اشتباه است یا عملیات فایل انجام نشد");}
        }));d.show();
    }
    private void confirmRestore(String payload){
        new AlertDialog.Builder(this).setTitle("بازیابی اطلاعات").setMessage("اطلاعات فعلی با فایل پشتیبان جایگزین شود؟")
            .setPositiveButton("بازیابی",(a,b)->{try{db.importJson(payload);ExpiryAlarmReceiver.runNow(this);toast("بازیابی انجام شد");showDashboard();}catch(Exception e){alert("خطا",e.getMessage());}}).setNegativeButton("انصراف",null).show();
    }
    private EditText passwordInput(String hint){
        EditText e=input(hint);e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);e.setTextDirection(View.TEXT_DIRECTION_LTR);return e;
    }
    private String digits(String s){
        StringBuilder b=new StringBuilder();for(int i=0;i<s.length();i++){int n=Character.digit(s.charAt(i),10);if(n>=0)b.append(n);}return b.toString();
    }
    private EditText moneyInput(String hint){
        EditText e=input(hint);e.setRawInputType(android.text.InputType.TYPE_CLASS_NUMBER);e.setTextDirection(View.TEXT_DIRECTION_LTR);
        e.addTextChangedListener(new TextWatcher(){
            boolean changing=false;
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int b,int c){}
            public void afterTextChanged(Editable value){
                if(changing)return;
                String raw=value.toString();String ds=digits(raw);
                if(ds.length()>15)ds=ds.substring(0,15);
                String formatted=ds.isEmpty()?"":money(Long.parseLong(ds));
                if(raw.equals(formatted))return;
                int cursor=Math.max(0,Math.min(e.getSelectionStart(),raw.length()));
                int remaining=digits(raw.substring(cursor)).length();
                changing=true;try{e.setText(formatted);int pos=formatted.length();while(pos>0&&remaining>0){if(Character.isDigit(formatted.charAt(--pos)))remaining--;}e.setSelection(pos);}finally{changing=false;}
            }
        });return e;
    }
    private long requiredMoney(EditText e){
        String s=digits(e.getText().toString());if(s.isEmpty())throw new IllegalArgumentException("مبلغ را وارد کن");return Long.parseLong(s);
    }
    private long parseMoney(String s){
        try{return Long.parseLong(digits(s));}catch(Exception e){return 0;}
    }

    private String money(long v){
        return NumberFormat.getNumberInstance(Locale.US).format(v);
    }

    private void toast(String s){
        Toast.makeText(this,s,Toast.LENGTH_SHORT).show();
    }

    private void alert(String t,String m){
        new AlertDialog.Builder(this)
                .setTitle(t)
                .setMessage(m)
                .setPositiveButton("باشه",null)
                .show();
    }
}

