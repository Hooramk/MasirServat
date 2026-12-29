package ir.hooranet.vpnmanager;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import org.json.JSONArray;
import org.json.JSONObject;

public class DbHelper extends SQLiteOpenHelper {
    public DbHelper(Context c) { super(c, "hooranet_vpn.db", null, 5); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE clients (_id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,phone TEXT,username TEXT NOT NULL UNIQUE,password_enc TEXT,vpn_type TEXT,server_name TEXT,start_jalali TEXT,expiry_jalali TEXT,start_epoch INTEGER,expiry_epoch INTEGER,amount INTEGER DEFAULT 0,purchase_cost INTEGER DEFAULT 0,paid INTEGER DEFAULT 1,notes TEXT,created_at INTEGER,archived INTEGER DEFAULT 0,notified_expiry_epoch INTEGER DEFAULT 0)");
        db.execSQL("CREATE TABLE renewals (_id INTEGER PRIMARY KEY AUTOINCREMENT,client_id INTEGER,old_username TEXT,new_username TEXT,old_expiry_jalali TEXT,new_expiry_jalali TEXT,amount INTEGER DEFAULT 0,purchase_cost INTEGER DEFAULT 0,paid INTEGER DEFAULT 1,created_at INTEGER)");
        db.execSQL("CREATE TABLE permanent_customers (_id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,phone TEXT,created_at INTEGER,updated_at INTEGER)");
        db.execSQL("CREATE UNIQUE INDEX idx_permanent_customers_phone ON permanent_customers(phone) WHERE phone IS NOT NULL AND phone <> '';");
        db.execSQL("CREATE INDEX idx_clients_expiry ON clients(expiry_epoch)");
        db.execSQL("CREATE INDEX idx_clients_name ON clients(name)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        if(oldV < 2){
            db.execSQL("CREATE TABLE IF NOT EXISTS permanent_customers (_id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,phone TEXT,created_at INTEGER,updated_at INTEGER)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_permanent_customers_phone ON permanent_customers(phone) WHERE phone IS NOT NULL AND phone <> '';");
        }
        if(oldV < 3){
            db.execSQL("ALTER TABLE clients ADD COLUMN purchase_cost INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE renewals ADD COLUMN purchase_cost INTEGER DEFAULT 0");
        }
        if(oldV < 4){
            db.execSQL("ALTER TABLE clients ADD COLUMN archived INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE clients ADD COLUMN notified_expiry_epoch INTEGER DEFAULT 0");
        }
        if(oldV < 5){
            db.execSQL("ALTER TABLE clients ADD COLUMN password_enc TEXT");
            db.execSQL("ALTER TABLE renewals ADD COLUMN old_username TEXT");
            db.execSQL("ALTER TABLE renewals ADD COLUMN new_username TEXT");
        }
    }

    public long saveClient(Long id, String name, String phone, String username, String password, String type,
                           String server, String start, String expiry, long startEpoch, long expiryEpoch,
                           long amount, long purchaseCost, boolean paid, String notes) throws Exception {
        ContentValues v = new ContentValues();
        v.put("name", name.trim()); v.put("phone", phone.trim()); v.put("username", username.trim());
        v.put("password_enc", Vault.seal(password));
        v.put("vpn_type", type); v.put("server_name", server.trim());
        v.put("start_jalali", start); v.put("expiry_jalali", expiry);
        v.put("start_epoch", startEpoch); v.put("expiry_epoch", expiryEpoch);
        v.put("amount", amount); v.put("purchase_cost", purchaseCost); v.put("paid", paid ? 1 : 0); v.put("notes", notes.trim());
        if (id == null) v.put("created_at", System.currentTimeMillis());
        SQLiteDatabase db = getWritableDatabase();
        if (id == null) return db.insertOrThrow("clients", null, v);
        Cursor old=getClient(id);
        long oldExpiry=old.moveToFirst()?old.getLong(old.getColumnIndexOrThrow("expiry_epoch")):0;
        old.close();
        if(oldExpiry!=expiryEpoch) { v.put("notified_expiry_epoch",0); v.put("archived",0); }
        db.update("clients", v, "_id=?", new String[]{String.valueOf(id)});
        return id;
    }

    public Cursor list(String q) { return searchClients(q,1); }
    public Cursor listArchived(String q) { return searchClients(q,3); }
    // 0 all, 1 active, 2 expiring, 3 archived, 4 unpaid
    public Cursor searchClients(String q,int filter) {
        String where="1=1";
        if(filter==1) where="archived=0";
        if(filter==2) where="archived=0 AND expiry_epoch<="+(System.currentTimeMillis()+7L*86400000L);
        if(filter==3) where="archived=1";
        if(filter==4) where="(paid=0 OR EXISTS (SELECT 1 FROM renewals r WHERE r.client_id=clients._id AND r.paid=0))";
        String s="%"+(q==null?"":q.trim())+"%";
        return getReadableDatabase().rawQuery("SELECT * FROM clients WHERE "+where+
            " AND (name LIKE ? OR phone LIKE ? OR username LIKE ? OR server_name LIKE ? OR EXISTS "+
            "(SELECT 1 FROM renewals r WHERE r.client_id=clients._id AND (r.old_username LIKE ? OR r.new_username LIKE ?))) ORDER BY archived,expiry_epoch",new String[]{s,s,s,s,s,s});
    }
    public Cursor renewalHistory(long id){
        return getReadableDatabase().rawQuery("SELECT * FROM renewals WHERE client_id=? ORDER BY created_at DESC,_id DESC",new String[]{String.valueOf(id)});
    }
    public Cursor expiryCandidates() { return getReadableDatabase().rawQuery("SELECT _id,name,expiry_epoch,notified_expiry_epoch,archived FROM clients",null); }
    public void markExpiryNotified(long id,long expiry) {
        ContentValues v=new ContentValues(); v.put("notified_expiry_epoch",expiry);
        getWritableDatabase().update("clients",v,"_id=? AND expiry_epoch=?",new String[]{String.valueOf(id),String.valueOf(expiry)});
    }
    public void archiveClient(long id) { ContentValues v=new ContentValues(); v.put("archived",1); getWritableDatabase().update("clients",v,"_id=?",new String[]{String.valueOf(id)}); }
    public void archiveClientIfUnchanged(long id,long expiry) {
        ContentValues v=new ContentValues(); v.put("archived",1);
        getWritableDatabase().update("clients",v,"_id=? AND expiry_epoch=? AND archived=0",new String[]{String.valueOf(id),String.valueOf(expiry)});
    }
    public void restoreClient(long id) { ContentValues v=new ContentValues(); v.put("archived",0); getWritableDatabase().update("clients",v,"_id=?",new String[]{String.valueOf(id)}); }
    public int archivedCount() { return count("archived=1",null); }

    public Cursor getClient(long id) {
        return getReadableDatabase().rawQuery("SELECT * FROM clients WHERE _id=?", new String[]{String.valueOf(id)});
    }

    public int count(String where, String[] args) {
        Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM clients" + (where==null?"":" WHERE "+where), args);
        c.moveToFirst(); int n=c.getInt(0); c.close(); return n;
    }

    public long sumRevenue() {
        Cursor c=getReadableDatabase().rawQuery("SELECT COALESCE((SELECT SUM(amount) FROM clients),0)+COALESCE((SELECT SUM(amount) FROM renewals),0)", null);
        c.moveToFirst(); long n=c.getLong(0); c.close(); return n;
    }

    public long sumPurchase() {
        Cursor c=getReadableDatabase().rawQuery("SELECT COALESCE((SELECT SUM(purchase_cost) FROM clients),0)+COALESCE((SELECT SUM(purchase_cost) FROM renewals),0)", null);
        c.moveToFirst(); long n=c.getLong(0); c.close(); return n;
    }

    public long sumProfit() {
        return sumRevenue()-sumPurchase();
    }

    private long scalarLong(String sql,String[] args){
        Cursor c=getReadableDatabase().rawQuery(sql,args);
        long n=0;
        if(c.moveToFirst()) n=c.getLong(0);
        c.close();
        return n;
    }

    public long monthlyRevenue(long from,long to){
        String[] a={String.valueOf(from),String.valueOf(to)};
        long sales=scalarLong("SELECT COALESCE(SUM(amount),0) FROM clients WHERE created_at>=? AND created_at<?",a);
        long renewals=scalarLong("SELECT COALESCE(SUM(amount),0) FROM renewals WHERE created_at>=? AND created_at<?",a);
        return sales+renewals;
    }

    public long monthlyPurchase(long from,long to){
        String[] a={String.valueOf(from),String.valueOf(to)};
        long sales=scalarLong("SELECT COALESCE(SUM(purchase_cost),0) FROM clients WHERE created_at>=? AND created_at<?",a);
        long renewals=scalarLong("SELECT COALESCE(SUM(purchase_cost),0) FROM renewals WHERE created_at>=? AND created_at<?",a);
        return sales+renewals;
    }

    public long monthlyProfit(long from,long to){
        return monthlyRevenue(from,to)-monthlyPurchase(from,to);
    }

    public long monthlyUnpaid(long from,long to){
        String[] a={String.valueOf(from),String.valueOf(to)};
        long sales=scalarLong("SELECT COALESCE(SUM(amount),0) FROM clients WHERE paid=0 AND created_at>=? AND created_at<?",a);
        long renewals=scalarLong("SELECT COALESCE(SUM(amount),0) FROM renewals WHERE paid=0 AND created_at>=? AND created_at<?",a);
        return sales+renewals;
    }

    public Cursor monthlyDebtors(long from,long to){
        String[] a={
                String.valueOf(from),String.valueOf(to),
                String.valueOf(from),String.valueOf(to)
        };
        String sql=
                "SELECT c._id AS client_id,c.name AS name,c.phone AS phone,c.username AS username,"+
                "c.amount AS amount,'فروش' AS debt_type,c.created_at AS created_at "+
                "FROM clients c WHERE c.paid=0 AND c.created_at>=? AND c.created_at<? "+
                "UNION ALL "+
                "SELECT c._id AS client_id,c.name AS name,c.phone AS phone,c.username AS username,"+
                "r.amount AS amount,'تمدید' AS debt_type,r.created_at AS created_at "+
                "FROM renewals r JOIN clients c ON c._id=r.client_id "+
                "WHERE r.paid=0 AND r.created_at>=? AND r.created_at<? "+
                "ORDER BY created_at DESC";
        return getReadableDatabase().rawQuery(sql,a);
    }

    public int monthlySalesCount(long from,long to){
        return (int)scalarLong("SELECT COUNT(*) FROM clients WHERE created_at>=? AND created_at<?",new String[]{String.valueOf(from),String.valueOf(to)});
    }

    public int monthlyRenewalCount(long from,long to){
        return (int)scalarLong("SELECT COUNT(*) FROM renewals WHERE created_at>=? AND created_at<?",new String[]{String.valueOf(from),String.valueOf(to)});
    }

    public int renewalCount(long id) {
        Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM renewals WHERE client_id=?", new String[]{String.valueOf(id)});
        c.moveToFirst(); int n=c.getInt(0); c.close(); return n;
    }

    public long savePermanentCustomer(Long id, String name, String phone) {
        String n=name==null?"":name.trim();
        String p=phone==null?"":phone.trim();
        if(n.isEmpty()) throw new IllegalArgumentException("نام مشتری اجباری است");

        SQLiteDatabase db=getWritableDatabase();
        ContentValues v=new ContentValues();
        v.put("name",n);
        v.put("phone",p);
        v.put("updated_at",System.currentTimeMillis());

        if(id!=null){
            db.update("permanent_customers",v,"_id=?",new String[]{String.valueOf(id)});
            return id;
        }

        if(!p.isEmpty()){
            Cursor c=db.rawQuery("SELECT _id FROM permanent_customers WHERE phone=? LIMIT 1",new String[]{p});
            if(c.moveToFirst()){
                long existing=c.getLong(0);
                c.close();
                db.update("permanent_customers",v,"_id=?",new String[]{String.valueOf(existing)});
                return existing;
            }
            c.close();
        }

        Cursor same=db.rawQuery("SELECT _id FROM permanent_customers WHERE name=? AND IFNULL(phone,'')=? LIMIT 1",new String[]{n,p});
        if(same.moveToFirst()){
            long existing=same.getLong(0);
            same.close();
            return existing;
        }
        same.close();

        v.put("created_at",System.currentTimeMillis());
        return db.insertOrThrow("permanent_customers",null,v);
    }

    public Cursor listPermanentCustomers() {
        return getReadableDatabase().rawQuery("SELECT * FROM permanent_customers ORDER BY name COLLATE NOCASE ASC",null);
    }

    public Cursor getPermanentCustomer(long id) {
        return getReadableDatabase().rawQuery("SELECT * FROM permanent_customers WHERE _id=?",new String[]{String.valueOf(id)});
    }

    public void deletePermanentCustomer(long id) {
        getWritableDatabase().delete("permanent_customers","_id=?",new String[]{String.valueOf(id)});
    }

    public void deleteClient(long id) {
        SQLiteDatabase db=getWritableDatabase();
        db.delete("renewals","client_id=?",new String[]{String.valueOf(id)});
        db.delete("clients","_id=?",new String[]{String.valueOf(id)});
    }

    public void renew(long id, int months, long amount, long purchaseCost, boolean paid,
                      boolean replaceAccount, String newUser, String password, long startEpoch, long newEpoch) throws Exception {
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try {
            String oldUser,oldJ;
            long oldEpoch;
            try(Cursor c=getClient(id)){
                if(!c.moveToFirst()) throw new IllegalArgumentException("مشتری یافت نشد");
                oldEpoch=c.getLong(c.getColumnIndexOrThrow("expiry_epoch"));
                oldJ=c.getString(c.getColumnIndexOrThrow("expiry_jalali"));
                oldUser=c.getString(c.getColumnIndexOrThrow("username"));
            }
            if(!replaceAccount){
                newUser=oldUser;
                newEpoch=PersianDateUtil.addMonths(Math.max(oldEpoch,System.currentTimeMillis()),months);
            } else if(newUser.trim().isEmpty() || password.isEmpty() || newEpoch<=startEpoch) {
                throw new IllegalArgumentException("نام کاربری، رمز و تاریخ معتبر لازم است");
            }
            String newJ=PersianDateUtil.format(newEpoch);
            ContentValues v=new ContentValues();
            v.put("expiry_epoch",newEpoch); v.put("expiry_jalali",newJ);
            v.put("archived",0); v.put("notified_expiry_epoch",0);
            if(replaceAccount){
                v.put("username",newUser.trim()); v.put("password_enc",Vault.seal(password));
                v.put("start_epoch",startEpoch); v.put("start_jalali",PersianDateUtil.format(startEpoch));
            }
            if(db.update("clients",v,"_id=?",new String[]{String.valueOf(id)})!=1)
                throw new IllegalStateException("تمدید ثبت نشد");
            ContentValues r=new ContentValues();
            r.put("client_id",id); r.put("old_username",oldUser); r.put("new_username",newUser.trim());
            r.put("old_expiry_jalali",oldJ); r.put("new_expiry_jalali",newJ);
            r.put("amount",amount); r.put("purchase_cost",purchaseCost); r.put("paid",paid?1:0); r.put("created_at",System.currentTimeMillis());
            db.insertOrThrow("renewals",null,r);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    private JSONArray tableToJson(String table) throws Exception {
        JSONArray a=new JSONArray();
        Cursor c=getReadableDatabase().rawQuery("SELECT * FROM "+table,null);
        String[] cols=c.getColumnNames();
        while(c.moveToNext()){
            JSONObject o=new JSONObject();
            for(String col:cols){
                int i=c.getColumnIndex(col);
                int type=c.getType(i);
                if(col.equals("password_enc")) o.put("password",Vault.open(c.getString(i)));
                else if(type==Cursor.FIELD_TYPE_INTEGER) o.put(col,c.getLong(i));
                else if(type==Cursor.FIELD_TYPE_NULL) o.put(col,JSONObject.NULL);
                else o.put(col,c.getString(i));
            }
            a.put(o);
        }
        c.close();
        return a;
    }

    public String exportJson() throws Exception {
        JSONObject root=new JSONObject();
        root.put("version",3);
        root.put("exported_at",System.currentTimeMillis());
        root.put("clients",tableToJson("clients"));
        root.put("renewals",tableToJson("renewals"));
        root.put("permanent_customers",tableToJson("permanent_customers"));
        return root.toString(2);
    }

    public void importJson(String json) throws Exception {
        JSONObject root=new JSONObject(json);
        JSONArray clients=root.getJSONArray("clients");
        JSONArray renewals=root.optJSONArray("renewals");
        JSONArray permanentCustomers=root.optJSONArray("permanent_customers");
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            db.delete("renewals",null,null);
            db.delete("clients",null,null);
            db.delete("permanent_customers",null,null);
            for(int i=0;i<clients.length();i++){
                ContentValues v=jsonValues(clients.getJSONObject(i));
                db.insertOrThrow("clients",null,v);
            }
            if(renewals!=null){
                for(int i=0;i<renewals.length();i++){
                    ContentValues v=jsonValues(renewals.getJSONObject(i));
                    db.insertOrThrow("renewals",null,v);
                }
            }
            if(permanentCustomers!=null){
                for(int i=0;i<permanentCustomers.length();i++){
                    ContentValues v=jsonValues(permanentCustomers.getJSONObject(i));
                    db.insertOrThrow("permanent_customers",null,v);
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private ContentValues jsonValues(JSONObject o) throws Exception {
        ContentValues v=new ContentValues();
        JSONArray names=o.names();
        if(names==null) return v;
        for(int i=0;i<names.length();i++){
            String k=names.getString(i);
            Object x=o.get(k);
            if(k.equals("password")) v.put("password_enc",Vault.seal(x==JSONObject.NULL?"":String.valueOf(x)));
            else if(k.equals("password_enc")) throw new IllegalArgumentException("فرمت رمز پشتیبان نامعتبر است");
            else if(x==JSONObject.NULL) v.putNull(k);
            else if(x instanceof Number) v.put(k,((Number)x).longValue());
            else v.put(k,String.valueOf(x));
        }
        return v;
    }
}

