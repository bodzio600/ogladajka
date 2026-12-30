package pl.ogladajka;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;
import org.json.*;
import java.util.*;
import java.io.*;

public class Main extends Activity {
    static final String SITE="https://zaluknij.cc", LIST=SITE+"/filmy-online/";
    SharedPreferences db;
    LinearLayout home,nav;
    FrameLayout root;
    GridLayout grid;
    TextView note;
    WebView web;
    EditText query;
    LinearLayout searchRow;
    String script,seed,playerScript;
    int page=1,tab=0;
    boolean visible,loading;
    int seriesPage=1,sort=0;
    // The grid holds pages first..page (or seriesFirst..seriesPage); ahead is 1 while the next one is being fetched.
    int first=1,seriesFirst=1,ahead;
    long moreAt;
    Set<String> shown=new HashSet<>();
    int order;
    final String[] modes={"Nowe odcinki","Ostatnio dodane","Popularne","Najczęściej oglądane (30 dni)","Wszystkie"};
    final String[] orders={"Nowe działające linki","Ostatnio dodane","Liczba głosów","Rok produkcji","Odsłony","Ocena"};
    final String[] orderCodes={"link","date","vote","premiere","view","rate"};
    final String[] codes={"latest_episodes","recent_series","popular_series","most_viewed_recently","all_series"};
    LinearLayout filmFilters,seriesFilters,searchFilters;
    int found;
    final String[] foundOrders={"Od najnowszych","A–Z"};
    String seriesUrl(){
        String base=SITE+"/seriale-online/index";
        return sort==0&&seriesPage+ahead==1?base:base+"?url=seriale-online%2Findex&sort="+codes[sort]+"&page="+(seriesPage+ahead);
    }
    String detail,title;
    boolean lucky;
    JSONArray current;
    View fullscreen,tile;
    WebChromeClient.CustomViewCallback exit;
    WebView player;
    final java.util.concurrent.ThreadPoolExecutor pictures=(java.util.concurrent.ThreadPoolExecutor)java.util.concurrent.Executors.newFixedThreadPool(3);
    // One background thread and a cache on disk, so ratings never compete with posters or a film.
    final java.util.concurrent.ThreadPoolExecutor ratings=(java.util.concurrent.ThreadPoolExecutor)java.util.concurrent.Executors.newFixedThreadPool(1,r->{
        Thread t=new Thread(r);t.setPriority(Thread.MIN_PRIORITY);return t;
    });
    SharedPreferences imdb;
    static final long DAY=86400000L;
    void rating(TextView badge,ImageView art,String name,String year,boolean series,Runnable known){
        String key=ratingKey(name,year,series);
        String[] saved=imdb.getString(key,"|0").split("\\|");
        showRating(badge,saved[0],saved.length==3?saved[2]:"");
        if(saved.length==3)poster(art,saved[2],150,name,year,series);
        if(System.currentTimeMillis()-Long.parseLong(saved[1])<(saved[0].isEmpty()?2:7)*DAY){
            if(series&&saved.length==3&&!imdb.contains("y:"+saved[2]))ratings.execute(()->{seriesYear(saved[2]);badge.post(known);});
            return;
        }
        ratings.execute(()->{
            try{
                String[] value=lookUp(name,year,series);
                badge.post(()->{showRating(badge,value[0],value[2]);if(saved.length<3)poster(art,value[2],150,name,year,series);known.run();});
            }catch(IOException|JSONException ignored){}
        });
    }
    static String ratingKey(String name,String year,boolean series){return (series?"s:":"f:"+year+":")+name;}
    // The site gives no year for a series, so the first one comes from IMDb or Filmweb and is kept under its id.
    String seriesYear(String id){
        if(id.isEmpty()||imdb.contains("y:"+id))return imdb.getString("y:"+id,"");
        JSONObject info=object(maybe(id.startsWith("fw")?FILMWEB+"/title/"+id.substring(2)+"/info":"https://v3.sg.media-imdb.com/suggestion/x/"+id+".json"));
        JSONArray hits=info.optJSONArray("d");
        String year=info.optString("year");
        for(int i=0;hits!=null&&i<hits.length();i++)if(id.equals(hits.optJSONObject(i).optString("id")))year=hits.optJSONObject(i).optString("y");
        if(info.length()>0)imdb.edit().putString("y:"+id,year).apply();
        return year;
    }
    static boolean series(JSONArray row){return row.optString(1).startsWith("/serial-online/");}
    // Year of a tile, or "" for a series not looked up yet.
    String year(JSONArray row){
        if(!series(row))return row.optString(2);
        String[] saved=imdb.getString(ratingKey(row.optString(0).replace("&amp;","&"),"",true),"").split("\\|",-1);
        return saved.length==3?imdb.getString("y:"+saved[2],""):"";
    }
    String caption(JSONArray row){
        String year=year(row),episode=row.optString(2).startsWith("Odc.")?row.optString(2):"";
        String meta=episode+(episode.isEmpty()||year.isEmpty()?"":"  ·  ")+year;
        if(!row.optString(5).isEmpty())return meta+"   ★ "+row.optString(5);
        return row.optString(4).isEmpty()?meta:meta+(meta.isEmpty()?"":"  ·  ")+row.optString(4);
    }
    // Returns {rating, time, IMDb id}; the first and last are empty when nothing matched.
    synchronized String[] lookUp(String name,String year,boolean series) throws IOException,JSONException{
        String id=findRating(name,year,series);
        if(id.isEmpty())id=filmweb(name.split(" / "),year,series);
        String line=(id.isEmpty()?"":id.startsWith("fw")?filmwebScore(id):score(id))+"|"+System.currentTimeMillis()+"|"+id;
        imdb.edit().putString(ratingKey(name,year,series),line).apply();
        if(series)seriesYear(id);
        return line.split("\\|",-1);
    }
    static String from(String id){return id.startsWith("fw")?"Filmweb ":"IMDb ";}
    void showRating(TextView badge,String value,String id){
        badge.setText(from(id)+value);badge.setVisibility(value.isEmpty()?View.GONE:View.VISIBLE);
    }
    static String plain(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
    java.nio.LongBuffer scores;
    long scoresTried;
    // IMDb's official daily file, stored as sorted (title id * 128 + rating * 10) and read through mmap.
    void loadScores() throws IOException{
        File file=new File(getFilesDir(),"imdb.bin");
        long now=System.currentTimeMillis();
        if((!file.exists()||now-file.lastModified()>7*DAY)&&now-scoresTried>600000){
            scoresTried=now;
            java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL("https://datasets.imdbws.com/title.ratings.tsv.gz").openConnection();
            c.setConnectTimeout(8000);c.setReadTimeout(15000);c.setUseCaches(false);
            try(BufferedReader in=new BufferedReader(new InputStreamReader(new java.util.zip.GZIPInputStream(c.getInputStream(),65536),"US-ASCII"),65536)){
                long[] all=new long[2000000];
                int n=0;
                in.readLine();
                for(String line;(line=in.readLine())!=null;){
                    int tab1=line.indexOf('\t'),tab2=line.indexOf('\t',tab1+1);
                    if(n==all.length)all=Arrays.copyOf(all,n+500000);
                    all[n++]=Long.parseLong(line.substring(2,tab1))*128+Math.round(Float.parseFloat(line.substring(tab1+1,tab2))*10);
                }
                if(n<1000000)throw new IOException("ratings file is too short");
                Arrays.sort(all,0,n);
                File part=new File(getFilesDir(),"imdb.part");
                try(java.nio.channels.FileChannel out=new RandomAccessFile(part,"rw").getChannel()){
                    out.truncate(0);
                    out.map(java.nio.channels.FileChannel.MapMode.READ_WRITE,0,n*8L).asLongBuffer().put(all,0,n);
                }
                if(!part.renameTo(file))throw new IOException("ratings file not saved");
                scores=null;
            }catch(IOException|NumberFormatException e){
                if(!file.exists())throw new IOException(e);
            }finally{c.disconnect();}
        }
        if(scores==null)try(java.nio.channels.FileChannel in=new RandomAccessFile(file,"r").getChannel()){
            scores=in.map(java.nio.channels.FileChannel.MapMode.READ_ONLY,0,in.size()).asLongBuffer();
        }
    }
    String score(String id){
        if(!id.matches("tt\\d+"))return "";
        long want=Long.parseLong(id.substring(2));
        int low=0,high=scores.limit()-1;
        while(low<=high){
            int mid=(low+high)>>>1;
            long at=scores.get(mid)>>7;
            if(at==want){long r=scores.get(mid)&127;return r/10+"."+r%10;}
            if(at<want)low=mid+1;else high=mid-1;
        }
        return "";
    }
    // Returns the IMDb id, or "" when no title matches: a missing rating is better than one of another film.
    String findRating(String name,String year,boolean series) throws IOException,JSONException{
        loadScores();
        String[] titles=name.split(" / ");
        for(String type:series?new String[]{"series"}:new String[]{"movie","series"}){
            String sure="",before="";
            for(String title:titles){
                String word=android.net.Uri.encode(title)+".json",top="",hint="";
                JSONArray found=new JSONObject(read("https://v3-cinemeta.strem.io/catalog/"+type+"/top/search="+word)).optJSONArray("metas");
                for(int i=0;found!=null&&i<Math.min(10,found.length());i++){
                    JSONObject m=found.getJSONObject(i);
                    String id=m.optString("imdb_id");
                    if(matches(titles,m.optString("name"),year,m.optString("releaseInfo"),series)&&!score(id).isEmpty())return id;
                    if(i==0)top=id;
                }
                JSONArray hints=new JSONObject(read("https://v3.sg.media-imdb.com/suggestion/x/"+word)).optJSONArray("d");
                for(int i=0;hints!=null&&i<hints.length();i++){
                    JSONObject m=hints.getJSONObject(i);
                    String id=m.optString("id"),released=m.optString("y");
                    if(!id.startsWith("tt")||m.optString("qid").matches("tvSeries|tvMiniSeries")!=type.equals("series"))continue;
                    if(matches(titles,m.optString("l"),year,released,series)&&!score(id).isEmpty())return id;
                    if(hint.isEmpty()&&(series||gap(year,released)<=1))hint=id;
                }
                // A translated title: trust it when both searches, or two of its names, lead to the same place.
                if(sure.isEmpty()&&!top.isEmpty()&&(top.equals(hint)||series&&top.equals(before))&&!score(top).isEmpty())sure=top;
                before=top;
            }
            if(!sure.isEmpty())return sure;
        }
        return "";
    }
    static final String FILMWEB="https://www.filmweb.pl/api/v1";
    // Asked only about titles, or posters, that IMDb does not have. Returns "fw" + id, or "" without an exact title match.
    static String filmweb(String[] titles,String year,boolean series) throws IOException,JSONException{
        for(String title:titles){
            JSONArray hits=new JSONObject(read(FILMWEB+"/live/search?pageSize=6&query="+android.net.Uri.encode(title))).optJSONArray("searchHits");
            for(int i=0;hits!=null&&i<hits.length();i++){
                JSONObject hit=hits.getJSONObject(i);
                if(!hit.optString("type").matches(series?"serial|tvshow":"film")||!matches(titles,hit.optString("matchedTitle"),"","",true))continue;
                String id=hit.optString("id");
                if(series||gap(year,new JSONObject(read(FILMWEB+"/title/"+id+"/info")).optString("year"))<=1)return "fw"+id;
            }
        }
        return "";
    }
    // A handful of votes says nothing about a film.
    static String filmwebScore(String id){
        try{
            JSONObject r=new JSONObject(read(FILMWEB+"/film/"+id.substring(2)+"/rating"));
            return r.optInt("count")<20?"":String.format(Locale.ROOT,"%.1f",r.optDouble("rate"));
        }catch(IOException|JSONException e){return "";}
    }
    static JSONObject filmwebCard(String id) throws IOException,JSONException{return new JSONObject(read(FILMWEB+"/film/"+id.substring(2)+"/preview"));}
    static String filmwebPoster(String id) throws IOException,JSONException{
        JSONObject p=filmwebCard(id).optJSONObject("poster");
        return p==null?"":"https://fwcdn.pl/fpo"+p.optString("path").replace("$","3");
    }
    static String names(JSONArray people){
        StringBuilder all=new StringBuilder();
        for(int i=0;people!=null&&i<Math.min(3,people.length());i++)all.append(i==0?"":", ").append(people.optJSONObject(i).optString("name"));
        return all.toString();
    }
    static int gap(String a,String b){
        return a.matches("\\d{4}")&&b.matches("\\d{4}.*")?Math.abs(Integer.parseInt(a)-Integer.parseInt(b.substring(0,4))):99;
    }
    static boolean matches(String[] titles,String name,String year,String released,boolean series){
        if(!series&&gap(year,released)>1)return false;
        for(String t:titles)if(!plain(t).isEmpty()&&plain(t).equals(plain(name)))return true;
        return false;
    }
    static String read(String url) throws IOException{
        java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(url).openConnection();
        c.setConnectTimeout(8000);c.setReadTimeout(8000);
        try(Scanner in=new Scanner(c.getInputStream(),"UTF-8").useDelimiter("\\A")){return in.hasNext()?in.next():"";}
        finally{c.disconnect();}
    }
    String key(){return key(ahead+(tab==3?seriesPage:page));}
    String key(int n){return tab==3?"s"+sort+"_"+n:order==0?"p"+n:"f"+order+"_"+n;}
    boolean last(){return tab==3?db.getString("next"+key(),"").isEmpty()&&array(db.getString(key(),"[]")).length()<48:db.contains(key())&&array(db.getString(key(),"[]")).length()<48;}
    // Called from the last rows of the grid: puts the next page below, from the saved copy when it is fresh enough.
    void more(){
        long now=SystemClock.uptimeMillis();
        if(loading||tab!=0&&tab!=3||now<moreAt||last())return;
        // shortcut: tiles are never recycled, so one grid stops at 15 pages; switch to a RecyclerView if that is too few.
        if((tab==3?seriesPage-seriesFirst:page-first)>=14){note.setText("Dużo już tego • Dalsze strony przyciskiem ›");return;}
        ahead=1;
        if(db.contains(key())&&System.currentTimeMillis()-db.getLong("t"+key(),0)<3*DAY){addPage();return;}
        moreAt=now+10000;
        fetch(true);
    }
    void addPage(){
        ahead=0;
        if(tab==3)seriesPage++;else page++;
        append(db.getString(key(),"[]"),shown);
        describe();
        step("✓  Strona "+(tab==3?seriesPage:page)+" gotowa, przewijaj dalej",2000);
    }
    // Says at the bottom of the screen what the app is doing; ms = 0 keeps it until the next step.
    TextView stepView;
    final Runnable stepDone=()->stepView.setVisibility(View.GONE);
    void step(String text,int ms){
        if(stepView==null){
            stepView=label("",15);stepView.setTextColor(0xfffff6ea);stepView.setPadding(dp(22),dp(10),dp(22),dp(10));
            stepView.setBackground(glass(22,0xf257284f,0xf21c0f24,AUTO));
            FrameLayout.LayoutParams at=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
            at.bottomMargin=dp(18);root.addView(stepView,at);
        }
        root.removeCallbacks(stepDone);
        stepView.setText(text);stepView.setVisibility(View.VISIBLE);stepView.bringToFront();
        if(ms>0)root.postDelayed(stepDone,ms);
    }
    void failed(String text){note.setText(text);step("✕  "+text,4000);}
    void describe(){
        int from=tab==3?seriesFirst:first,to=tab==3?seriesPage:page;
        note.setText((tab==3?sort==0?"Ostatnio dodane odcinki":"Seriale":"Filmy")+"   /   "+(from==to?"strona "+to:"strony "+from+"–"+to)+"    •    "+grid.getChildCount()+" pozycji"+(db.contains(key())?"":" • Brak kopii"));
    }
    void move(int delta){
        if(tab==3){
            if(delta>0&&last()){note.setText("To już ostatnia strona");return;}
            seriesPage=seriesFirst=Math.max(1,delta<0?seriesFirst-1:seriesPage+1);
            show(3);
        }else if(tab==0){
            if(delta>0&&last()){note.setText("To już ostatnia strona");return;}
            page=first=Math.max(1,delta<0?first-1:page+1);show(0);
        }
    }
    // Posters come from IMDb or Filmweb, so the site is asked only for lists and film pages.
    void poster(ImageView v,String id,int width,String name,String year,boolean series){
        if(!id.matches("(tt|fw)\\d+"))return;
        pictures.execute(()->{
            try{
                String src=imdb.getString("img:"+id,"");
                if(src.startsWith("-")&&System.currentTimeMillis()-Long.parseLong(src.substring(1))>2*DAY)src="";
                if(src.isEmpty()){
                    if(id.startsWith("fw"))src=filmwebPoster(id);
                    else{
                        JSONArray found=new JSONObject(read("https://v3.sg.media-imdb.com/suggestion/x/"+id+".json")).optJSONArray("d");
                        JSONObject image=null;
                        // IMDb may put its own promotions before the title.
                        for(int i=0;found!=null&&i<found.length();i++)if(id.equals(found.getJSONObject(i).optString("id")))image=found.getJSONObject(i).optJSONObject("i");
                        if(image!=null)src=image.optString("imageUrl");
                        else{
                            String other=filmweb(name.split(" / "),year,series);
                            if(!other.isEmpty())src=filmwebPoster(other);
                        }
                    }
                    if(!src.matches("https://(m\\.media-amazon\\.com|fwcdn\\.pl)/.+"))src="-"+System.currentTimeMillis();
                    imdb.edit().putString("img:"+id,src).apply();
                }
                if(!src.startsWith("-"))picture(v,src,width);
            }catch(IOException|JSONException ignored){}
        });
    }
    // Blocks, so call it from the pictures pool.
    void picture(ImageView v,String src,int width){
            java.net.HttpURLConnection c=null;
            try{
                c=(java.net.HttpURLConnection)new java.net.URL(src.replaceFirst("_V1_\\.jpg$",width<=150?"_V1_UX150_.jpg":"_V1_UX300_.jpg")).openConnection();
                c.setConnectTimeout(6000);c.setReadTimeout(7000);
                android.graphics.BitmapFactory.Options small=new android.graphics.BitmapFactory.Options();
                // Grid tiles take half the memory this way; a long grid has hundreds of them.
                if(width<=150)small.inPreferredConfig=android.graphics.Bitmap.Config.RGB_565;
                if(c.getResponseCode()!=200||c.getContentLength()>4000000)return;
                try(InputStream in=c.getInputStream()){
                    android.graphics.Bitmap bmp=android.graphics.BitmapFactory.decodeStream(in,null,small);
                    if(bmp!=null){
                        android.graphics.Bitmap thumb=android.graphics.Bitmap.createScaledBitmap(bmp,width,width*bmp.getHeight()/bmp.getWidth(),true);
                        v.post(()->v.setImageBitmap(thumb));
                    }
                }
            }catch(IOException ignored){}finally{if(c!=null)c.disconnect();}
    }
    static String maybe(String url){try{return read(url);}catch(IOException e){return "";}}
    static JSONObject object(String json){try{return new JSONObject(json);}catch(JSONException e){return new JSONObject();}}
    // Filmweb marks names like [person=12]Name[/person].
    static String clean(String s){return android.text.Html.fromHtml(s.replaceAll("\\[/?\\w+(=[^\\]]*)?\\]",""),0).toString().trim();}
    void section(LinearLayout box,String heading,String text){
        if(text.isEmpty())return;
        heading(box,heading);
        TextView v=label(text,14);
        v.setTextColor(0xffecd9dc);v.setPadding(0,0,0,0);v.setLineSpacing(dp(3),1);
        box.addView(v);
    }
    void heading(LinearLayout box,String text){
        // Small capitals with a thin line running to the edge.
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(0,dp(12),0,dp(7));
        TextView h=label(text.toUpperCase(new Locale("pl")),12);
        h.setTextColor(AUTO);h.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);h.setLetterSpacing(.12f);h.setPadding(0,0,dp(12),0);
        View rule=new View(this);rule.setBackgroundColor(0x40ffd0a8);
        bar.addView(h);bar.addView(rule,new LinearLayout.LayoutParams(0,dp(1),1));box.addView(bar);
    }
    // The most important actors first, as Filmweb's viewers rated the roles. Blocks.
    static JSONObject[] actors(JSONArray roles,JSONObject info){
        JSONArray main=info.optJSONArray("mainCast");
        List<String> ids=new ArrayList<>();
        for(int i=0;i<roles.length()&&ids.size()<7;i++)if("actors".equals(roles.optJSONObject(i).optString("profession")))ids.add(roles.optJSONObject(i).optString("person"));
        if(ids.isEmpty())for(int i=0;main!=null&&i<main.length();i++)ids.add(main.optJSONObject(i).optString("id"));
        return ids.parallelStream().map(i->object(maybe(FILMWEB+"/person/"+i+"/info"))).toArray(JSONObject[]::new);
    }
    static String photo(JSONObject person){return "https://fwcdn.pl/ppo"+person.optJSONObject("poster").optString("path").replace("$","2");}
    // Up to four small faces for the loading screen; the row stays empty when Filmweb has no photos.
    View faces(JSONArray row){
        LinearLayout all=new LinearLayout(this),line=new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);all.setAlpha(0);all.setVisibility(View.GONE);
        heading(all,"Aktorzy");all.addView(line);
        new Thread(()->{
            String id="";
            try{id=filmweb(row.optString(0).replace("&amp;","&").split(" / "),row.optString(2),row.optString(1).startsWith("/serial-online/"));}catch(IOException|JSONException ignored){}
            if(id.isEmpty())return;
            String film=FILMWEB+"/film/"+id.substring(2)+"/";
            JSONArray roles=array(maybe(film+"top-roles"));
            JSONObject[] people=java.util.Arrays.stream(actors(roles,roles.length()==0?object(maybe(film+"preview")):new JSONObject()))
                .filter(p->p.has("poster")&&!p.optString("name").isEmpty()).limit(4).toArray(JSONObject[]::new);
            line.post(()->{
                // The film may have started in the meantime.
                if(!line.isAttachedToWindow()||pictures.isShutdown())return;
                for(JSONObject one:people){
                    LinearLayout tile=new LinearLayout(this);tile.setOrientation(LinearLayout.VERTICAL);tile.setGravity(Gravity.CENTER_HORIZONTAL);tile.setVisibility(View.GONE);
                    ImageView face=new ImageView(this);face.setScaleType(ImageView.ScaleType.CENTER_CROP);round(face,26);
                    tile.addView(face,dp(52),dp(52));
                    TextView name=label(one.optString("name"),12);name.setTextColor(0xfffff6ea);name.setMaxLines(2);name.setGravity(Gravity.CENTER);name.setPadding(dp(4),dp(5),dp(4),0);
                    name.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_BALANCED);
                    tile.addView(name,-1,-2);line.addView(tile,new LinearLayout.LayoutParams(0,-2,1));
                    pictures.execute(()->{
                        picture(face,photo(one),dp(52));
                        face.post(()->{if(face.getDrawable()!=null){tile.setVisibility(View.VISIBLE);all.setVisibility(View.VISIBLE);all.animate().alpha(1).setDuration(400);}});
                    });
                }
            });
        }).start();
        return all;
    }
    // The long version of the film card, filled with Polish data from Filmweb.
    void details(LinearLayout box,JSONArray row){
        TextView state=label("Szukam aktorów, opinii i ciekawostek…",13);
        state.setTextColor(0xffcbaab8);state.setPadding(0,dp(10),0,0);box.addView(state);
        String[] titles=row.optString(0).replace("&amp;","&").split(" / ");
        String year=row.optString(2);
        boolean series=row.optString(1).startsWith("/serial-online/");
        new Thread(()->{
            String id="";
            try{id=filmweb(titles,year,series);}catch(IOException|JSONException ignored){}
            if(id.isEmpty()){state.post(()->state.setText("Nie ma więcej informacji o tym tytule."));return;}
            String film=FILMWEB+"/film/"+id.substring(2)+"/";
            String[] got=java.util.stream.Stream.of("preview","description","rating","critics/rating","top-roles","curiosities").parallel().map(s->maybe(film+s)).toArray(String[]::new);
            JSONObject info=object(got[0]),votes=object(got[2]),critics=object(got[3]);
            JSONArray trivia=array(got[5]);
            JSONObject[] people=actors(array(got[4]),info);
            JSONObject review=info.has("mainReviewId")?object(maybe(FILMWEB+"/review/"+info.optString("mainReviewId")+"/preview")):new JSONObject();
            StringBuilder facts=new StringBuilder(),lands=new StringBuilder(),opinions=new StringBuilder(),extras=new StringBuilder();
            JSONObject original=info.optJSONObject("originalTitle");
            append(facts,original==null?"":"Tytuł oryginalny: "+original.optString("title"));
            JSONArray countries=info.optJSONArray("countries");
            for(int i=0;countries!=null&&i<countries.length();i++)
                lands.append(i==0?"":", ").append(new Locale("",countries.optJSONObject(i).optString("code")).getDisplayCountry(new Locale("pl")));
            append(facts,lands.length()==0?"":"Kraj: "+lands);
            if(votes.optInt("count")>=20)opinions.append(String.format(new Locale("pl"),"★ Widzowie Filmwebu: %.1f / 10   (liczba ocen: %,d)",votes.optDouble("rate"),votes.optInt("count")));
            if(critics.optInt("count")>0)opinions.append(opinions.length()==0?"":"\n").append(String.format(new Locale("pl"),"★ Krytycy: %.1f / 10   (liczba ocen: %d)",critics.optDouble("rate"),critics.optInt("count")));
            JSONObject author=review.optJSONObject("author");
            if(!review.optString("teaser").isEmpty())opinions.append(opinions.length()==0?"":"\n\n").append("„").append(clean(review.optString("title"))).append("”\n")
                .append(clean(review.optString("teaser"))).append("\n– ").append(author==null?"":author.optString("name",author.optString("nickName"))+", ").append("recenzja na Filmwebie");
            for(int i=0;i<Math.min(5,trivia.length());i++)extras.append(i==0?"":"\n").append("•  ").append(clean(trivia.optJSONObject(i).optString("curiosity")));
            String plot=clean(object(got[1]).optString("synopsis"));
            state.post(()->{
                state.setText("▼  Przewiń w dół po więcej");
                section(box,series?"O serialu":"O filmie",facts.toString());
                if(people.length>0){
                    heading(box,"Aktorzy");
                    LinearLayout line=new LinearLayout(this);
                    for(JSONObject one:people){
                        if(one.optString("name").isEmpty())continue;
                        LinearLayout tile=new LinearLayout(this);tile.setOrientation(LinearLayout.VERTICAL);tile.setPadding(0,0,dp(12),0);
                        ImageView face=new ImageView(this);face.setScaleType(ImageView.ScaleType.CENTER_CROP);face.setBackgroundColor(0x22ffffff);round(face,12);
                        tile.addView(face,dp(92),dp(128));
                        TextView name=label(one.optString("name"),12);name.setTextColor(0xfffff6ea);name.setMaxLines(2);name.setPadding(0,dp(5),0,0);
                        tile.addView(name,dp(92),-2);line.addView(tile);
                        if(one.has("poster")&&!pictures.isShutdown())pictures.execute(()->picture(face,photo(one),dp(92)));
                    }
                    box.addView(line);
                }
                section(box,"Opinie",opinions.toString());
                section(box,"Fabuła",plot);
                section(box,"Ciekawostki",extras.toString());
                TextView from=label("Dane: Filmweb",11);from.setTextColor(0xffcbaab8);from.setPadding(0,dp(14),0,0);box.addView(from);
            });
        }).start();
    }
    JSONObject card=new JSONObject();
    TextView busy;
    static String part(String json,String name){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("\""+name+"\":(\\[[^\\]]*\\]|\"[^\"]*\")").matcher(json);
        return m.find()?m.group(1).replaceAll("[\\[\\]\"]","").replace(",",", "):"";
    }
    static String length(String runtime){
        String digits=runtime.replaceAll("\\D.*","");
        if(digits.isEmpty())return "";
        int min=Integer.parseInt(digits);
        return min<60?min+" min":min/60+" h"+(min%60==0?"":" "+min%60+" min");
    }
    static void append(StringBuilder line,String text){
        if(!text.isEmpty())line.append(line.length()==0?"":"   •   ").append(text);
    }
    // Poster, facts and description, shared by the film menu and the loading screen.
    LinearLayout filmCard(int posterWidth,int lines){
        JSONArray row=current;
        JSONObject data=card;
        LinearLayout box=new LinearLayout(this),words=new LinearLayout(this);
        ImageView art=new ImageView(this);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);art.setImageResource(R.drawable.logo);round(art,14);
        box.addView(art,dp(posterWidth),dp(posterWidth*3/2));
        words.setOrientation(LinearLayout.VERTICAL);words.setPadding(dp(16),0,0,0);
        String show=row.optString(0).replace("&amp;","&");
        TextView name=label(show,20),facts=label("",13),about=label(data.optString("description"),13),people=label("",12);
        name.setTag("name");name.setTextColor(0xfffff6ea);name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        about.setTextColor(0xffecd9dc);about.setMaxLines(lines);about.setEllipsize(android.text.TextUtils.TruncateAt.END);
        people.setTextColor(0xffcbaab8);people.setMaxLines(2);
        words.addView(name);
        if(!title.equals(row.optString(0))){TextView episode=label(title,15);episode.setTextColor(AUTO);words.addView(episode);}
        words.addView(facts);
        if(about.length()>0)words.addView(about);
        words.addView(people);
        for(int i=0;i<words.getChildCount();i++)words.getChildAt(i).setPadding(0,0,0,dp(7));
        box.addView(words,new LinearLayout.LayoutParams(0,-2,1));
        String year=row.optString(2),genre=data.optString("genre");
        boolean series=row.optString(1).startsWith("/serial-online/");
        String shown=series?year(row):year;
        showFacts(facts,"","",shown,"",genre);
        new Thread(()->{
            try{
                String[] saved=imdb.getString(ratingKey(show,year,series),"").split("\\|",-1);
                String[] found=saved.length==3&&!saved[2].isEmpty()?saved:lookUp(show,year,series);
                if(found[2].isEmpty())return;
                facts.post(()->poster(art,found[2],dp(posterWidth),show,year,series));
                String made=series?seriesYear(found[2]):year;
                String director,cast,runtime,kind,plot;
                if(found[2].startsWith("fw")){
                    JSONObject meta=filmwebCard(found[2]),story=meta.optJSONObject("plot");
                    JSONArray kinds=meta.optJSONArray("genres");
                    director=names(meta.optJSONArray("directors"));cast=names(meta.optJSONArray("mainCast"));
                    runtime=meta.optInt("duration")>0?meta.optInt("duration")+" min":"";
                    kind=genre.isEmpty()&&kinds!=null&&kinds.length()>0?kinds.getJSONObject(0).getJSONObject("name").optString("text"):genre;
                    plot=story==null?"":story.optString("synopsis");
                }else{
                    String meta=read("https://v3-cinemeta.strem.io/meta/"+(series?"series":"movie")+"/"+found[2]+".json");
                    director=clean(part(meta,"director"));cast=clean(part(meta,"cast"));runtime=part(meta,"runtime");kind=genre;plot="";
                }
                facts.post(()->{
                    showFacts(facts,from(found[2]),found[0],made,length(runtime),kind);
                    if(about.length()==0&&!plot.isEmpty()){about.setText(plot);about.setPadding(0,0,0,dp(7));if(about.getParent()==null)words.addView(about,words.indexOfChild(people));}
                    StringBuilder who=new StringBuilder();
                    append(who,director.isEmpty()?"":"Reżyseria: "+director);
                    append(who,cast.isEmpty()?"":"Obsada: "+cast);
                    people.setText(who);
                });
            }catch(IOException|JSONException ignored){}
        }).start();
        return box;
    }
    void showFacts(TextView v,String source,String rating,String year,String length,String genre){
        StringBuilder line=new StringBuilder();
        append(line,rating.isEmpty()?"":"★ "+source+rating);
        append(line,year);append(line,length);append(line,genre);
        android.text.SpannableString text=new android.text.SpannableString(line);
        if(!rating.isEmpty())text.setSpan(new android.text.style.ForegroundColorSpan(0xffffd65c),0,2+source.length()+rating.length(),0);
        v.setTextColor(AUTO);v.setText(text);
    }
    void loadDetail(String path,String name){
        query.removeCallbacks(search);
        if(loading){closeWeb();web.stopLoading();}
        detail=SITE+path;title=name;lucky=path.equals("/zaskocz-mnie");
        fetch(true);
    }
    void display(String json){
        String address=detail;
        closeWeb();
        JSONObject data;
        try{data=new JSONObject(json);}catch(JSONException ex){note.setText("Nie udało się odczytać karty");return;}
        JSONArray episodes=data.optJSONArray("episodes"),sources=data.optJSONArray("sources");
        if(episodes==null||sources==null)return;
        boolean random=lucky;
        lucky=false;
        if(random){
            current=data.optJSONArray("page").put(data.optString("poster"));
            title=current.optString(0);tile=nav.getChildAt(3);
        }
        card=data;
        JSONArray row=current;
        String name=title;
        note.setText(title);
        Map<Integer,List<JSONArray>> seasons=new LinkedHashMap<>();
        for(int i=0;i<episodes.length();i++){
            JSONArray ep=episodes.optJSONArray(i);
            seasons.computeIfAbsent(ep.optInt(0),n->new ArrayList<>()).add(ep);
        }
        List<CharSequence> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        if(tile==nav.getChildAt(3)){labels.add("🎲  Losuj inny film");actions.add(()->{dialogs.remove(dialogs.size()-1);surprise();});}
        for(Map.Entry<Integer,List<JSONArray>> season:seasons.entrySet()){
            List<JSONArray> list=season.getValue();
            String label="Sezon "+season.getKey()+"   ·   "+list.size()+" odc.";
            labels.add(label);
            actions.add(()->{
                String[] names=new String[list.size()];
                for(int j=0;j<names.length;j++)names[j]=list.get(j).optString(1);
                choices(label,names,i->loadDetail(list.get(i).optString(2),names[i]));
            });
        }
        String series=data.optString("series");
        if(series.startsWith("/serial-online/")&&episodes.length()==0){
            labels.add("Wszystkie sezony i odcinki");actions.add(()->loadDetail(series,current.optString(0)));
        }
        List<JSONArray> links=new ArrayList<>();
        for(int i=0;i<sources.length();i++)links.add(sources.optJSONArray(i));
        links.removeIf(l->unavailable.contains(l.optString(2)));
        int watch=links.isEmpty()?-1:labels.size();
        if(watch>=0){
            labels.add(watchLabel(links.size()));
            actions.add(()->{
                if(links.isEmpty()){restore();Toast.makeText(this,"Wszystkie filmy z tych źródeł zostały skasowane",Toast.LENGTH_LONG).show();return;}
                List<JSONArray> now=new ArrayList<>(links);
                CharSequence[] names=new CharSequence[now.size()];
                Runnable fill=()->{for(int i=0;i<names.length;i++)names[i]=sourceLabel(now.get(i));};
                fill.run();
                choices("Wybierz źródło",names,i->{current=row;title=name;card=data;media=address;tried.clear();play(now.get(i).optString(2));});
                AlertDialog list=dialogs.get(dialogs.size()-1);
                // Back from a film: show which sources worked.
                list.setOnShowListener(x->{fill.run();((BaseAdapter)list.getListView().getAdapter()).notifyDataSetChanged();});
            });
        }
        boolean empty=labels.isEmpty();
        labels.add("🎬  Zwiastun");actions.add(()->trailer(row));
        if(empty)Toast.makeText(this,"Brak dostępnych źródeł dla tego tytułu",Toast.LENGTH_SHORT).show();
        String info=current.optString(2)+"   "+current.optString(4)+"   "+data.optString("info")+"\n\n"+data.optString("description");
        if(!info.trim().isEmpty()){
            labels.add("Opis i szczegóły");
            actions.add(()->{
                current=row;title=name;card=data;
                LinearLayout column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);
                column.setPadding(dp(26),dp(24),dp(26),dp(24));column.addView(filmCard(150,8));details(column,row);
                ScrollView full=new ScrollView(this);full.addView(column);
                AlertDialog d=new AlertDialog.Builder(this).setView(full).setOnDismissListener(x->restore()).create();
                d.getWindow().setBackgroundDrawable(glass(24,0xfa57284f,0xfc1c0f24,0x77ffdcc0));
                d.show();d.getWindow().setLayout(dp(840),dp(500));full.requestFocus();
            });
        }
        if(db.getInt("at:"+address,0)>0){
            labels.add("Zacznij od początku");
            actions.add(()->{db.edit().putInt("at:"+address,-1).apply();restore();Toast.makeText(this,"Wybierz źródło, film ruszy od początku",Toast.LENGTH_SHORT).show();});
        }
        labels.add("Otwórz w serwisie");actions.add(()->open(address));
        String fav="fav:"+current.optString(1);
        boolean saved=db.contains(fav);
        labels.add(saved?"Usuń z ulubionych":"Dodaj do ulubionych");
        actions.add(()->{
            if(saved)db.edit().remove(fav).apply();
            else db.edit().putString(fav,"["+current+"]").apply();
            for(AlertDialog dialog:dialogs)dialog.dismiss();
            dialogs.clear();star(current.optString(1),current.optString(0));
        });
        CharSequence[] items=labels.toArray(new CharSequence[0]);
        View top=filmCard(96,3);
        TextView head=top.findViewWithTag("name");
        choices(name,items,i->actions.get(i).run(),top);
        AlertDialog menu=dialogs.get(dialogs.size()-1);
        if(watch>=0)dropDead(links,()->{
            items[watch]=watchLabel(links.size());
            ((BaseAdapter)menu.getListView().getAdapter()).notifyDataSetChanged();
        });
        menu.setOnShowListener(x->head.setText(progressTitle(row.optString(0).replace("&amp;","&"),address)));
        head.setText(progressTitle(row.optString(0).replace("&amp;","&"),address));
    }
    Dialog trailer;
    // Plays the trailer in YouTube's own player, in a window above the film menu. Closing it brings the menu back.
    void trailer(JSONArray row){
        String name=row.optString(0).replace("&amp;","&"),path=row.optString(1),year=row.optString(2);
        FrameLayout box=new FrameLayout(this);box.setBackground(backdrop());
        WebView w=new WebView(this);
        w.setBackgroundColor(0);w.setFocusable(false);
        w.getSettings().setJavaScriptEnabled(true);
        w.getSettings().setDomStorageEnabled(true);
        w.getSettings().setMediaPlaybackRequiresUserGesture(false);
        w.getSettings().setAllowFileAccess(false);
        w.getSettings().setAllowContentAccess(false);
        box.addView(w);
        TextView info=label("Szukam zwiastuna…",18);info.setTextColor(0xfffff6ea);
        box.addView(info,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        Dialog d=new Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);d.setContentView(box);
        trailer=d;
        d.setOnDismissListener(x->{trailer=null;box.removeView(w);w.destroy();if(!isDestroyed())restore();});
        d.setOnKeyListener((x,k,e)->{
            String js=k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER||k==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE?"toggle()":
                k==KeyEvent.KEYCODE_DPAD_LEFT||k==KeyEvent.KEYCODE_MEDIA_REWIND?"seek(-10)":
                k==KeyEvent.KEYCODE_DPAD_RIGHT||k==KeyEvent.KEYCODE_MEDIA_FAST_FORWARD?"seek(10)":null;
            if(js!=null&&e.getAction()==KeyEvent.ACTION_DOWN)w.evaluateJavascript("window.toggle&&"+js,null);
            return js!=null;
        });
        w.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return r.isForMainFrame();}
            public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail x){d.dismiss();return true;}
        });
        w.setWebChromeClient(new WebChromeClient(){
            // trailer.html reports through its title.
            public void onReceivedTitle(WebView v,String state){
                if(trailer!=d)return;
                if(state.equals("play"))info.setVisibility(View.GONE);
                if(state.equals("fail"))Toast.makeText(Main.this,"Nie udało się włączyć zwiastuna",Toast.LENGTH_LONG).show();
                if(state.equals("fail")||state.equals("end"))d.dismiss();
            }
        });
        d.show();
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(()->{
            List<String> ids=null;
            try{ids=Trailer.find(name,path,year,path.startsWith("/serial-online/"));}catch(IOException ignored){}
            List<String> found=ids;
            runOnUiThread(()->{
                if(trailer!=d)return;
                if(found==null||found.isEmpty()){
                    Toast.makeText(this,found==null?"Nie udało się połączyć z YouTube":"Nie ma zwiastuna do tego tytułu",Toast.LENGTH_LONG).show();
                    d.dismiss();return;
                }
                info.setText("Włączam zwiastun…");
                try{w.loadDataWithBaseURL("https://pl.ogladajka/",asset("trailer.html").replace("IDS",new JSONArray(found).toString()),"text/html","UTF-8",null);}
                catch(Exception ex){d.dismiss();}
            });
        }).start();
    }
    static String ago(long ms){
        long min=ms/60000;
        return min<1?"przed chwilą":min<60?min+" min temu":min<1440?min/60+" godz. temu":min<2880?"wczoraj":min/1440+" dni temu";
    }
    static final String RELEASES="https://github.com/bodzio600/ogladajka/releases/";
    // releases/latest redirects to .../tag/vX.Y, which tells the version without the limits of GitHub's API.
    void checkUpdate(){
        new Thread(()->{
            try{
                String here=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
                java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(RELEASES+"latest").openConnection();
                c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(8000);
                String to;
                try{to=c.getHeaderField("Location");}finally{c.disconnect();}
                if(to==null||!to.startsWith(RELEASES+"tag/v"))return;
                String there=to.substring((RELEASES+"tag/v").length());
                if(!Version.newer(there,here))return;
                // Every skipped version adds its changes; without them the question is still asked.
                StringBuilder news=new StringBuilder();
                JSONArray all=array(maybe("https://api.github.com/repos/bodzio600/ogladajka/releases?per_page=30"));
                for(int i=0;i<all.length();i++){
                    JSONObject one=all.optJSONObject(i);
                    String version=one.optString("tag_name").replaceFirst("^v","");
                    if(!one.optBoolean("prerelease")&&Version.newer(version,here)&&!Version.newer(version,there))news.append(Version.changes(one.optString("body")));
                }
                root.post(()->offerUpdate(there,news.toString().trim()));
            }catch(IOException|android.content.pm.PackageManager.NameNotFoundException ignored){}
        }).start();
    }
    void offerUpdate(String version,String news){
        // Never over a film or an open menu; the next start asks again.
        if(isFinishing()||isDestroyed()||player!=null||trailer!=null||detail!=null||!dialogs.isEmpty())return;
        LinearLayout top=new LinearLayout(this);top.setOrientation(LinearLayout.VERTICAL);
        TextView name=label("Jest nowa Oglądajka "+version,20),changes=label(news,14);
        name.setTextColor(0xfffff6ea);name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);name.setPadding(0,0,0,0);top.addView(name);
        if(!news.isEmpty()){
            heading(top,"Co nowego");
            changes.setTextColor(0xffecd9dc);changes.setPadding(0,0,0,dp(4));changes.setLineSpacing(dp(3),1);
            changes.setMaxLines(10);changes.setEllipsize(android.text.TextUtils.TruncateAt.END);top.addView(changes);
        }
        choices(name.getText().toString(),new String[]{"Zainstaluj teraz","Później"},i->{
            dialogs.clear();restore();
            if(i==0)new Thread(()->install(version)).start();
        },top);
    }
    // A film still noted here was cut off: the app crashed or was closed behind it. Asked once.
    void offerFilm(){
        JSONArray was=array(db.getString("open",""));
        if(was.length()<5||!dialogs.isEmpty()||player!=null)return;
        db.edit().remove("open").apply();
        current=was.optJSONArray(0);title=was.optString(1);card=was.optJSONObject(2);media=was.optString(3);
        if(current==null||card==null)return;
        int at=db.getInt("at:"+media,0);
        choices(title,new String[]{"▶  Oglądaj dalej"+(at>30?" od "+stamp(at):""),"Nie teraz"},i->{
            dialogs.clear();
            if(i!=0){restore();return;}
            if(loading){closeWeb();web.stopLoading();}
            due=true;tried.clear();play(was.optString(4));
        },filmCard(96,3));
    }
    // Android asks the user to confirm and refuses a file signed with another key.
    void install(String version){
        root.post(()->step("⟳  Pobieram wersję "+version+"…",0));
        android.content.pm.PackageInstaller installer=getPackageManager().getPackageInstaller();
        int id=-1;
        try{
            android.content.pm.PackageInstaller.SessionParams params=new android.content.pm.PackageInstaller.SessionParams(android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(getPackageName());
            id=installer.createSession(params);
            java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(RELEASES+"download/v"+version+"/Ogladajka.apk").openConnection();
            c.setConnectTimeout(8000);c.setReadTimeout(15000);
            try(android.content.pm.PackageInstaller.Session session=installer.openSession(id)){
                try(InputStream in=c.getInputStream();OutputStream out=session.openWrite("apk",0,c.getContentLength())){
                    byte[] part=new byte[65536];
                    for(int n;(n=in.read(part))>0;)out.write(part,0,n);
                    session.fsync(out);
                }finally{c.disconnect();}
                // The system fills in the result, so from Android 12 the intent has to be mutable.
                int flags=PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0);
                session.commit(PendingIntent.getBroadcast(this,0,new Intent(INSTALL).setPackage(getPackageName()),flags).getIntentSender());
            }
            root.post(()->step("Potwierdź instalację, a potem otwórz Oglądajkę jeszcze raz",15000));
        }catch(IOException|RuntimeException e){
            if(id>=0)try{installer.abandonSession(id);}catch(RuntimeException ignored){}
            root.post(()->step("Nie udało się pobrać nowej wersji • Spróbuję przy następnym starcie",6000));
        }
    }
    // Random, so that no other app can send us a fake result with its own screen to open.
    final String INSTALL="pl.ogladajka.INSTALL."+UUID.randomUUID();
    final BroadcastReceiver installed=new BroadcastReceiver(){
        public void onReceive(Context context,Intent i){
            int status=i.getIntExtra(android.content.pm.PackageInstaller.EXTRA_STATUS,1);
            if(status==android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION)startActivity((Intent)i.getParcelableExtra(Intent.EXTRA_INTENT));
            else if(status==android.content.pm.PackageInstaller.STATUS_FAILURE_ABORTED)step("Aktualizacja odłożona",3000);
            else if(status!=android.content.pm.PackageInstaller.STATUS_SUCCESS)step("Android nie zainstalował nowej wersji • Pobierz ją z GitHuba",8000);
        }
    };
    static String watchLabel(int count){return "▶  Oglądaj   ·   źródła: "+count;}
    // Many links lead to deleted films. Asks every host while the menu is read and drops the ones answering 404.
    void dropDead(List<JSONArray> links,Runnable changed){
        String agent=WebSettings.getDefaultUserAgent(this);
        for(JSONArray link:links.toArray(new JSONArray[0]))new Thread(()->{
            try{
                java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(link.optString(2)).openConnection();
                c.setConnectTimeout(6000);c.setReadTimeout(6000);c.setRequestProperty("User-Agent",agent);
                int status;
                try{status=c.getResponseCode();}finally{c.disconnect();}
                if(status==404||status==410)root.post(()->{unavailable.add(link.optString(2));if(links.remove(link))changed.run();});
            }catch(IOException ignored){}
        }).start();
    }
    CharSequence sourceLabel(JSONArray source){
        String text=source.optString(0)+"    "+source.optString(1);
        long last=db.getLong("src:"+source.optString(2),0);
        if(last==0)return text;
        android.text.SpannableString line=new android.text.SpannableString(text+"     ●  "+(last>0?"działało ":"błąd ")+
            ago(System.currentTimeMillis()-Math.abs(last)));
        line.setSpan(new android.text.style.ForegroundColorSpan(last>0?AUTO:ERROR),text.length(),line.length(),0);
        return line;
    }
    int marked;
    // Remembers the last result of the open source: the time, negative after an error.
    void mark(boolean ok){
        int result=ok?1:-1;
        if(marked==result)return;
        marked=result;
        db.edit().putLong("src:"+selectedSource,result*System.currentTimeMillis()).apply();
    }
    String progressTitle(String name,String address){
        int pos=db.getInt("at:"+address,0);
        return name+(pos>0?"   •   "+stamp(pos)+" / "+stamp(db.getInt("len:"+address,0)):"");
    }
    final List<AlertDialog> dialogs=new ArrayList<>();
    void choices(String heading,CharSequence[] labels,java.util.function.IntConsumer select){choices(heading,labels,select,null);}
    void choices(String heading,CharSequence[] labels,java.util.function.IntConsumer select,View top){
        AlertDialog d=new AlertDialog.Builder(this).setTitle(heading).setCustomTitle(top).setItems(labels,null).create();
        if(top!=null)top.setPadding(dp(22),dp(18),dp(22),dp(8));
        dialogs.add(d);
        d.setOnCancelListener(x->{dialogs.remove(d);restore();});
        d.getWindow().setBackgroundDrawable(glass(24,0xfa57284f,0xfc1c0f24,0x77ffdcc0));
        d.getWindow().setDimAmount(.58f);
        d.show();
        if(top!=null)d.getWindow().setLayout(dp(660),-2);
        d.getListView().setSelector(glass(16,0x55ff9a5c,0x33e0567a,0x99ffd0a8));
        d.getListView().setPadding(dp(12),dp(4),dp(12),dp(14));
        d.getListView().setClipToPadding(true);
        d.getListView().setOnItemClickListener((parent,v,i,id)->{d.getListView().setTag(i);d.dismiss();select.accept(i);});
    }
    void restore(){
        if(!dialogs.isEmpty()){
            AlertDialog d=dialogs.get(dialogs.size()-1);d.show();
            if(d.getListView().getTag() instanceof Integer)d.getListView().setSelection((Integer)d.getListView().getTag());
        }
        else{
            if(tile!=null&&tile.isAttachedToWindow())tile.requestFocus();
            if(tab==3)describe();
            renew(0);
        }
    }
    final Set<String> tried=new HashSet<>();
    boolean lost;
    boolean online(){return ((android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE)).getActiveNetwork()!=null;}
    void gone(){unavailable.add(selectedSource);next("filmu już tam nie ma");}
    // A broken source hands the film over to the next one, which continues from the saved position.
    void next(String why){
        mark(false);tried.add(selectedSource);
        String from=android.net.Uri.parse(selectedSource).getHost(),url=null;
        JSONArray sources=card.optJSONArray("sources");
        for(int i=0;sources!=null&&url==null&&i<sources.length();i++){
            String u=sources.optJSONArray(i).optString(2);
            if(!tried.contains(u)&&!unavailable.contains(u))url=u;
        }
        releasePlayer();
        if(url==null){
            db.edit().remove("open").apply();restore();
            Toast.makeText(this,"Żadne źródło teraz nie działa • Spróbuj później albo wybierz inny film",Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this,from+": "+why+" • Próbuję "+android.net.Uri.parse(url).getHost(),Toast.LENGTH_LONG).show();
        play(url);
    }
    void fail(WebView w,String message){
        if(player!=w)return;
        if(online()){next(message);return;}
        releasePlayer();restore();
        Toast.makeText(this,"Brak internetu • Sprawdź połączenie i spróbuj ponownie",Toast.LENGTH_LONG).show();
    }
    final Set<String> unavailable=new HashSet<>();
    String media,selectedSource;
    TextView clock,hint,calm;
    FrameLayout cover;
    long opened,lastOK;
    int presses;
    boolean started,auto,fromStart;
    int resumeAt,resumeTries;
    ProgressBar timeline;
    LinearLayout hud;
    long showUntil,backUntil;
    String stamp(int seconds){
        return String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60);
    }
    ProgressBar bar(){
        ProgressBar p=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        p.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffffa45c));
        p.setMax(1000);
        return p;
    }
    void track(WebView w){
        if(player!=w)return;
        w.evaluateJavascript("window.ogladajka?window.ogladajka('info'):document.readyState==='loading'?0:-1",json->{
            if(player!=w)return;
            // onPageFinished waits for every ad on the page, so inject as soon as the DOM is ready.
            if("-1".equals(json))w.evaluateJavascript(playerScript,null);
            if("\"gone\"".equals(json)){gone();return;}
            if("\"adblock\"".equals(json)){next("wymaga wyłączenia blokady reklam");return;}
            JSONArray state=array(json);
            int pos=state.optInt(3),length=state.optInt(6);
            if(length>0&&pos>0&&state.optInt(1)>=2)started=true;
            // A cross-origin frame hides its state, so sound is the only sign that the film already plays.
            if(presses>0&&"IFRAME".equals(state.optString(0))&&((android.media.AudioManager)getSystemService(AUDIO_SERVICE)).isMusicActive())started=true;
            showHint(state);
            boolean broken=state.length()>5&&!state.isNull(5);
            // Doodstream can need 50 s for the first picture, so a loading film gets twice that long.
            boolean stuck=!started&&"VIDEO".equals(state.optString(0))&&!state.optBoolean(2)&&!state.optBoolean(7)&&SystemClock.uptimeMillis()-Math.max(opened,lastOK)>90000;
            if(broken||stuck||auto&&!started&&state.length()==0&&SystemClock.uptimeMillis()-opened>45000){
                if(!online()){lost=true;w.postDelayed(()->track(w),1500);return;}
                if(lost){String same=selectedSource;releasePlayer();play(same);return;}
                next(broken?"film nie działa":stuck?"film się nie ładuje":"nie widać odtwarzacza");
                return;
            }
            if(started)mark(true);
            if(auto&&!started)autoClick(state);
            // Hosts remember the position too, so starting over needs an explicit rewind.
            if(started&&fromStart){
                if(pos>20&&resumeTries++<5){
                    w.evaluateJavascript("window.ogladajka('seekTo',0)",null);
                    w.postDelayed(()->track(w),1500);
                    return;
                }
                fromStart=false;
            }
            if(started&&resumeAt>0){
                if(pos<resumeAt-15&&resumeTries++<5){
                    w.evaluateJavascript("window.ogladajka('seekTo',"+resumeAt+")",null);
                    w.postDelayed(()->track(w),1500);
                    return;
                }
                resumeAt=0;
            }
            if(started&&pending==0&&length>0&&pos>=0&&pos<=length){
                if(timeline.getProgress()==0)showUntil=SystemClock.uptimeMillis()+4500;
                timeline.setMax(length);timeline.setProgress(pos);
                clock.setText(stamp(pos)+"  /  "+stamp(length));
                hud.setVisibility(state.optBoolean(2)||SystemClock.uptimeMillis()<showUntil?View.VISIBLE:View.GONE);
                if(length>60){watched=pos;watchedLength=length;}
                if(Math.abs(watched-db.getInt("at:"+media,0))>=10)savePosition();
            }
            w.postDelayed(()->track(w),1500);
        });
    }
    int watched=-1,watchedLength;
    // Every save rewrites the whole catalog file (over 200 KB), so track() calls this every 10 s and the end of a film adds the rest.
    void savePosition(){
        if(watched<0||watched==db.getInt("at:"+media,0))return;
        db.edit().putInt("at:"+media,watched).putInt("len:"+media,watchedLength).apply();
        View tile=grid.findViewWithTag(media.substring(SITE.length()));
        if(tile!=null)updateBar((LinearLayout)tile,media);
    }
    // Building a ProgressBar takes a third of the time of a whole tile, so only started films get one.
    void updateBar(LinearLayout tile,String address){
        int pos=db.getInt("at:"+address,0),length=db.getInt("len:"+address,0);
        ProgressBar p=(ProgressBar)tile.getChildAt(3);
        if(pos<=0||length<=0){if(p!=null)tile.removeView(p);return;}
        if(p==null)tile.addView(p=bar(),-1,dp(4));
        p.setProgress(Math.max(8,Math.round(1000f*pos/length)));
    }
    static final int AUTO=0xffffa45c,MANUAL=0xffd9a8ff,WAIT=0xff8fc7ff,ERROR=0xffff5a74;
    void autoClick(JSONArray state){
        long now=SystemClock.uptimeMillis();
        if(presses>=10||now-opened>60000){auto=false;return;}
        boolean frame="IFRAME".equals(state.optString(0));
        if(state.length()==0||!state.isNull(5)||!frame&&!state.optBoolean(2)&&!state.optBoolean(7)||now-lastOK<(frame?6000:2500))return;
        remote("start");
    }
    void showHint(JSONArray state){
        String text=null;
        int color=auto?AUTO:MANUAL;
        String mode=auto?"AUTOMAT":"RĘCZNIE";
        if(SystemClock.uptimeMillis()<backUntil){color=MANUAL;mode="WYJŚCIE";text="Naciśnij Wstecz jeszcze raz, aby wyjść z filmu";}
        else if(!online()){color=ERROR;mode="BRAK INTERNETU";text="Czekam, aż sieć wróci";}
        else if(!started){
            if(!state.isNull(5)&&state.length()>5){color=ERROR;mode="BŁĄD";text="Film nie działa • Wstecz, aby zmienić źródło";}
            else if(state.length()==0){
                if(SystemClock.uptimeMillis()-opened<45000){color=WAIT;mode="ŁADUJĘ";text="Otwieram odtwarzacz…";}
                else{color=ERROR;mode="BŁĄD";text="Brak odtwarzacza • Wstecz, aby zmienić źródło";}
            }
            else if(state.optBoolean(7))text=auto?(resumeAt>0?"Wznawiam od "+stamp(resumeAt):"Włączam od początku"):"← Wznów     → Od początku     OK zatwierdź";
            else if("VIDEO".equals(state.optString(0))&&!state.optBoolean(2)){color=WAIT;mode="STARTUJE";text="Film się ładuje…";}
            else if(auto)text=(presses==0?"Zaraz kliknę ▶ za Ciebie":"Klikam za Ciebie • "+presses)+"     OK = tryb ręczny";
            else text=presses==0?"Naciśnij OK, aby włączyć film":"Naciśnij OK jeszcze raz • Kliknięcie "+(presses+1);
        }
        hint.setVisibility(text==null?View.GONE:View.VISIBLE);
        boolean covered=auto&&!started;
        cover.setVisibility(covered?View.VISIBLE:View.GONE);
        calm.setVisibility(covered&&color!=ERROR?View.VISIBLE:View.GONE);
        FrameLayout.LayoutParams at=(FrameLayout.LayoutParams)hint.getLayoutParams();
        at.gravity=covered?Gravity.CENTER:Gravity.TOP|Gravity.CENTER_HORIZONTAL;
        at.topMargin=dp(covered?130:18);hint.setLayoutParams(at);
        if(text==null)return;
        hint.bringToFront();
        android.text.SpannableString line=new android.text.SpannableString("●  "+mode+"     "+text);
        line.setSpan(new android.text.style.ForegroundColorSpan(color),0,mode.length()+3,0);
        line.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD),0,mode.length()+3,0);
        if(line.toString().contentEquals(hint.getText()))return;
        hint.setText(line);hint.setTextColor(0xfffff6ea);
        hint.setBackground(glass(22,0xf24a2345,0xf2190c20,color));
    }
    // Host pages open spare low-latency audio channels next to the film; some boxes (Amlogic, Android 14) handle them badly.
    static final String CALM_AUDIO="(function(){['AudioContext','webkitAudioContext'].forEach(function(n){var A=window[n];"+
        "if(A&&!A.calm){window[n]=class extends A{constructor(o){super(Object.assign({},o,{latencyHint:'playback'}))}};window[n].calm=true}})})()";
    void play(String url){
        android.net.Uri uri=android.net.Uri.parse(url);
        if(!"https".equals(uri.getScheme())||uri.getHost()==null)return;
        selectedSource=url;
        db.edit().putString("open",new JSONArray().put(current).put(title).put(card).put(media).put(url).toString()).apply();
        player=new WebView(this);
        player.getSettings().setJavaScriptEnabled(true);
        player.getSettings().setMediaPlaybackRequiresUserGesture(true);
        player.getSettings().setDomStorageEnabled(true);
        player.getSettings().setAllowFileAccess(false);
        player.getSettings().setAllowContentAccess(false);
        player.getSettings().setSupportMultipleWindows(true);
        player.setBackgroundColor(0xff150a1a);
        player.setWebViewClient(new WebViewClient(){
            public boolean onRenderProcessGone(WebView w,RenderProcessGoneDetail d){fail(w,"odtwarzacz się zamknął");return true;}
            public void onPageStarted(WebView w,String u,android.graphics.Bitmap icon){
                if(player==w)w.evaluateJavascript(CALM_AUDIO,null);
            }
            public void onPageFinished(WebView w,String u){
                if(player!=w)return;
                w.evaluateJavascript(playerScript,null);
            }
            public void onReceivedError(WebView w,WebResourceRequest r,WebResourceError e){
                if(r.isForMainFrame())w.post(()->fail(w,"Nie udało się otworzyć źródła"));
            }
            public void onReceivedHttpError(WebView w,WebResourceRequest r,WebResourceResponse e){
                int status=e.getStatusCode();
                if(r.isForMainFrame())w.post(()->{
                    if(w==player&&(status==404||status==410)){
                        gone();
                    }else fail(w,"Błąd "+status);
                });
            }
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
                if(!r.isForMainFrame())return false;
                // Hosts keep moving their players to new domains, but the video id at the end of the address stays.
                android.net.Uri to=r.getUrl();
                String id=uri.getLastPathSegment();
                boolean same=id!=null&&id.length()>5&&id.equals(to.getLastPathSegment());
                if("https".equals(to.getScheme())&&to.getUserInfo()==null&&to.getPort()==-1&&(same||uri.getHost().equals(to.getHost())))return false;
                w.evaluateJavascript("!document.body||!document.body.innerText.trim()&&!document.querySelector('video,iframe')",j->{
                    if("true".equals(j))fail(w,"Przekierowanie poza hosting");
                });
                return true;
            }
        });
        player.setWebChromeClient(new WebChromeClient(){
            public void onShowCustomView(View view,CustomViewCallback callback){
                if(fullscreen!=null){callback.onCustomViewHidden();return;}
                fullscreen=view;exit=callback;root.addView(view);
                // The player may go full screen before the film starts, so keep the loading screen above it.
                for(View v:new View[]{cover,calm,hint,hud})v.bringToFront();
                view.requestFocus();
            }
            public void onHideCustomView(){leaveFullscreen();}
        });
        root.addView(player);player.requestFocus();player.loadUrl(url);
        // Otherwise the whole grid is drawn again under every frame of the film.
        home.setVisibility(View.INVISIBLE);
        root.removeCallbacks(idle);idle.run();
        hud=new LinearLayout(this);hud.setGravity(Gravity.CENTER_VERTICAL);
        hud.setBackground(glass(14,0xe94a2345,0xe9190c20,0x55ffffff));
        hud.setPadding(dp(12),0,dp(6),0);
        clock=label("",12);timeline=bar();
        hud.addView(timeline,new LinearLayout.LayoutParams(0,dp(5),1));hud.addView(clock);
        FrameLayout.LayoutParams pos=new FrameLayout.LayoutParams(dp(300),dp(32),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        pos.bottomMargin=dp(24);root.addView(hud,pos);hud.setVisibility(View.GONE);
        // Hides the host page while the app clicks; manual mode uncovers it.
        cover=new FrameLayout(this);cover.setBackground(backdrop());root.addView(cover);
        FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(dp(680),-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        // Pinned to the top, so the poster stays put when the faces arrive.
        fp.topMargin=dp(48);
        LinearLayout about=filmCard(150,4);((LinearLayout)about.getChildAt(1)).addView(faces(current));cover.addView(about,fp);
        calm=label("Nic nie ruszaj, my zajmujemy się klikaniem. Zaraz włączymy film.",14);
        FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER);
        cp.topMargin=dp(178);root.addView(calm,cp);
        opened=SystemClock.uptimeMillis();lastOK=0;presses=0;marked=0;backUntil=0;lost=false;started=false;auto=true;resumeTries=0;
        int saved=db.getInt("at:"+media,0);
        fromStart=saved==-1;
        resumeAt=saved>30&&saved<db.getInt("len:"+media,0)-60?saved:0;
        hint=label("Ładowanie odtwarzacza…",15);
        hint.setBackground(glass(18,0xf24a2345,0xf2190c20,0x77ffd0a8));
        hint.setPadding(dp(18),dp(9),dp(18),dp(9));
        FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        hp.topMargin=dp(18);root.addView(hint,hp);
        track(player);
    }
    int streak,pending;
    long lastSeek;
    boolean lastRight;
    final Runnable jump=()->{
        int by=pending;
        pending=0;
        if(player!=null&&by!=0)remote(by<0?"seekLeft":"seekRight",String.valueOf(Math.abs(by)));
    };
    // Seconds for the n-th quick press in a row: calm presses stay at 10, hammering speeds up.
    static int step(int press){return press<3?10:press<5?30:press<8?60:120;}
    void seek(boolean right){
        if(!started){remote(right?"seekRight":"seekLeft");return;}
        long now=SystemClock.uptimeMillis();
        streak=now-lastSeek<600&&right==lastRight?streak+1:1;
        lastSeek=now;lastRight=right;
        int by=right?step(streak):-step(streak);
        root.removeCallbacks(jump);
        pending+=by;
        if(timeline.getProgress()>0){
            timeline.setProgress(Math.max(1,timeline.getProgress()+by));
            clock.setText((right?"▶▶  ":"◀◀  ")+(streak>2?Math.abs(by)+" s   ":"")+stamp(timeline.getProgress())+"  /  "+stamp(timeline.getMax()));
            showUntil=now+4500;hud.setVisibility(View.VISIBLE);
        }
        // A single press jumps at once; a series is sent as one jump, so the film loads only the final place.
        if(streak==1)jump.run();else root.postDelayed(jump,400);
    }
    void remote(String action){remote(action,String.valueOf(resumeAt>0));}
    void remote(String action,String arg){
        showUntil=SystemClock.uptimeMillis()+4500;
        WebView w=player;
        w.evaluateJavascript("window.ogladajka && window.ogladajka('"+action+"',"+arg+")",j->{
            if(w!=player)return;
            if("\"playing\"".equals(j))return;
            if("\"restart\"".equals(j))resumeAt=0;
            if("\"blocked\"".equals(j)||"\"missing\"".equals(j)||"null".equals(j)){
                if(!auto)Toast.makeText(this,"Nie widzę przycisku odtwarzania • Wstecz zmienia źródło",Toast.LENGTH_SHORT).show();
                return;
            }
            // In a playing frame the first tap only shows the controls, so send the space key instead.
            boolean space=started&&action.equals("toggle")&&array(j).length()==2;
            if(space||"\"frameKey\"".equals(j)){
                int code=space?KeyEvent.KEYCODE_SPACE:action.equals("seekLeft")?KeyEvent.KEYCODE_DPAD_LEFT:KeyEvent.KEYCODE_DPAD_RIGHT;
                // The frame only understands its own arrow key, so a longer jump is that key several times.
                for(int i=space||!arg.matches("[0-9]+")?1:Integer.parseInt(arg)/10;i>0;i--){
                    w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
                    w.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));
                }
                return;
            }
            if("\"wait\"".equals(j))Toast.makeText(this,"Poczekaj na załadowanie filmu",Toast.LENGTH_SHORT).show();
            if((action.equals("toggle")||action.equals("start"))&&!started){lastOK=SystemClock.uptimeMillis();presses++;}
            JSONArray point=array(j);
            if(point.length()!=2)return;
            float x=(float)point.optDouble(0)*w.getWidth(),y=(float)point.optDouble(1)*w.getHeight();
            if(!(x>0&&x<w.getWidth()&&y>0&&y<w.getHeight()))return;

            long time=SystemClock.uptimeMillis();
            MotionEvent down=MotionEvent.obtain(time,time,MotionEvent.ACTION_DOWN,x,y,0);
            down.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
            w.dispatchTouchEvent(down);down.recycle();
            w.postDelayed(()->{
                if(w!=player)return;
                MotionEvent up=MotionEvent.obtain(time,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,x,y,0);
                up.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
                w.dispatchTouchEvent(up);up.recycle();
            },65);
        });
    }
    public boolean dispatchKeyEvent(KeyEvent e){
        if(player!=null){
            int k=e.getKeyCode();
            if(k==KeyEvent.KEYCODE_BACK){
                if(e.getAction()==KeyEvent.ACTION_UP)onBackPressed();
                return true;
            }
            if(k==KeyEvent.KEYCODE_DPAD_UP||k==KeyEvent.KEYCODE_DPAD_DOWN){
                if(e.getAction()==KeyEvent.ACTION_DOWN)((android.media.AudioManager)getSystemService(AUDIO_SERVICE)).adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC,
                    k==KeyEvent.KEYCODE_DPAD_UP?android.media.AudioManager.ADJUST_RAISE:android.media.AudioManager.ADJUST_LOWER,android.media.AudioManager.FLAG_SHOW_UI);
                return true;
            }
            String action=k==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE||k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER?"toggle":k==KeyEvent.KEYCODE_MENU?"full":
                    k==KeyEvent.KEYCODE_MEDIA_REWIND||k==KeyEvent.KEYCODE_DPAD_LEFT?"seekLeft":k==KeyEvent.KEYCODE_MEDIA_FAST_FORWARD||k==KeyEvent.KEYCODE_DPAD_RIGHT?"seekRight":null;
            if(action!=null){
                if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){
                    if(!started)auto=false;
                    if(action.startsWith("seek"))seek(action.equals("seekRight"));else remote(action);
                }
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }
    void leaveFullscreen(){
        if(fullscreen==null)return;
        root.removeView(fullscreen);fullscreen=null;exit.onCustomViewHidden();exit=null;
    }
    void releasePlayer(){
        savePosition();watched=-1;home.setVisibility(View.VISIBLE);
        root.removeCallbacks(jump);pending=0;streak=0;
        leaveFullscreen();
        if(hint!=null){root.removeView(hint);root.removeView(cover);root.removeView(calm);hint=null;}
        if(hud!=null){root.removeView(hud);hud=null;}
        if(player!=null){WebView old=player;player=null;root.removeView(old);old.stopLoading();old.destroy();}
    }
    int generation;
    String phrase="",results="[]";
    final Runnable search=()->fetch(false);
    void updateSearch(){
        query.removeCallbacks(search);
        if(loading){closeWeb();web.stopLoading();}
        phrase=query.getText().toString().trim();
        boolean cached=phrase.equals(db.getString("lastResult",null));
        results=cached?db.getString("results","[]"):"[]";
        draw();
        if(phrase.length()>=3 && (!cached||System.currentTimeMillis()-db.getLong("searched",0)>=3600000)){
            note.append(" • Szukam…");
            query.postDelayed(search,500);
        }
    }
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    String asset(String name){
        try(Scanner s=new Scanner(getAssets().open(name),"UTF-8")){return s.useDelimiter("\\A").next();}
        catch(IOException e){throw new IllegalStateException(e);}
    }
    TextView label(String name,int size){
        TextView v=new TextView(this);
        v.setText(name);v.setTextSize(size);v.setTextColor(0xffffd0a8);
        v.setPadding(dp(9),dp(6),dp(9),dp(6));
        return v;
    }
    LinearLayout filters(String[] names,java.util.function.IntConsumer pick){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(10),dp(2),0,dp(4));row.setClipChildren(false);
        TextView title=label("Sortuj",12);title.setTextColor(0xffcbaab8);title.setPadding(0,0,dp(6),0);row.addView(title);
        for(int i=0;i<names.length;i++){
            int n=i;
            Button chip=button(names[i],()->pick.accept(n));
            chip.setId(View.generateViewId());chip.setTextSize(12);chip.setPadding(dp(13),0,dp(13),0);chip.setMinHeight(0);chip.setMinimumHeight(0);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(28));lp.setMargins(dp(3),0,dp(3),0);
            row.addView(chip,lp);
        }
        home.addView(row);
        return row;
    }
    // The chosen chip of the visible filter row, or null where there is nothing to sort.
    View filter(){return tab==0?filmFilters.getChildAt(order+1):tab==3?seriesFilters.getChildAt(sort+1):tab==1?searchFilters.getChildAt(found+1):null;}
    Button button(String text,Runnable action){
        Button b=new Button(this);
        b.setAllCaps(false); b.setTextSize(14);b.setStateListAnimator(null); b.setText(text);b.setMaxLines(3);
        b.setPadding(dp(7),0,dp(7),0);b.setMinimumWidth(0);b.setMinWidth(0);
        b.setOnClickListener(v->action.run());
        b.setOnFocusChangeListener((v,f)->paint(b,f));
        paint(b,false);return b;
    }
    GradientDrawable glass(int radius,int top,int bottom,int edge){
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{top,bottom});
        bg.setCornerRadius(dp(radius));bg.setStroke(dp(1),edge);
        return bg;
    }
    GradientDrawable backdrop(){
        return new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff5a2450,0xff2c1535,0xff1c0f24,0xff4d1f33});
    }
    void paint(View b,boolean focus){
        boolean pill=b instanceof Button;
        int r=pill?24:19;
        b.setBackground(focus?glass(r,0xfffff0dc,0xffff9a5c,0xffffffff):
            b.isSelected()?glass(r,0x55ff8f5c,0x23d8507c,0x99ffb27a):
            "flat".equals(b.getTag())?glass(r,0,0,0):glass(r,pill?0x24ffffff:0x26ffffff,0x0affffff,0x35ffffff));
        if(pill)((Button)b).setTextColor(focus?0xff2a1020:b.isSelected()?0xffffc794:0xfffff3e8);
        if(b.isAttachedToWindow()){
            float scale=focus?(pill?1.035f:1.04f):1f;
            b.animate().scaleX(scale).scaleY(scale).setDuration(145).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
    }
    void round(View v,int radius){
        v.setOutlineProvider(new ViewOutlineProvider(){
            public void getOutline(View view,android.graphics.Outline o){
                o.setRoundRect(0,0,view.getWidth(),view.getHeight(),dp(radius));
            }
        });
        v.setClipToOutline(true);
    }
    void add(String title,Runnable run){
        Button b=button(title,run);
        b.setTag("flat");b.setPadding(dp(13),0,dp(13),0);b.setSingleLine();paint(b,false);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(36));
        lp.setMargins(dp(2),0,dp(2),0);nav.addView(b,lp);
    }
    void icon(String sign,String name,Runnable run){
        add(sign,run);
        Button b=(Button)nav.getChildAt(nav.getChildCount()-1);
        b.setTextSize(19);b.setPadding(0,0,0,dp(2));b.setContentDescription(name);
        b.getLayoutParams().width=dp(38);
    }
    int section(){return tab==0?0:tab==3?(sort==0?2:1):tab==1?4:5;}
    void series(int mode){
        if(tab!=3||sort!=mode)seriesPage=seriesFirst=1;
        sort=mode;show(3);
    }
    void surprise(){
        loadDetail("/zaskocz-mnie","Losuję film…");
        busy=label("🎲   Losuję film dla Ciebie…",20);busy.setTextColor(0xfffff6ea);
        busy.setPadding(dp(34),dp(20),dp(34),dp(20));busy.setBackground(glass(26,0xfa57284f,0xfc1c0f24,AUTO));
        root.addView(busy,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
    }
    public void onCreate(Bundle bundle){
        super.onCreate(bundle);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(installed,new IntentFilter(INSTALL),RECEIVER_NOT_EXPORTED);
        else registerReceiver(installed,new IntentFilter(INSTALL));
        db=getSharedPreferences("catalog",MODE_PRIVATE);imdb=getSharedPreferences("imdb5",MODE_PRIVATE);
        // Saved pages older than two weeks only take up memory; the first ones stay as an offline copy.
        SharedPreferences.Editor old=db.edit();
        for(String k:db.getAll().keySet())if(k.matches("t(p|[sf]\\d_)\\d+")&&!k.matches("tp1|t[sf]\\d_1")&&System.currentTimeMillis()-db.getLong(k,0)>14*DAY)
            old.remove(k).remove(k.substring(1)).remove("next"+k.substring(1));
        old.apply();
        try{android.net.http.HttpResponseCache.install(new File(getCacheDir(),"posters"),96L*1024*1024);}catch(IOException ignored){}
        if(!db.contains("posters")){
            SharedPreferences.Editor edit=db.edit().putBoolean("posters",true).remove("searched");
            for(String k:db.getAll().keySet())if(k.matches("p[0-9]+"))edit.remove("t"+k.substring(1));
            edit.apply();
        }
        script=asset("list.js");playerScript=asset("player.js");seed=asset("seed.json");
        root=new FrameLayout(this);setContentView(root);
        home=new LinearLayout(this);home.setOrientation(LinearLayout.VERTICAL);
        getWindow().setBackgroundDrawable(backdrop());
        home.setPadding(dp(25),dp(8),dp(25),dp(8));
        root.addView(home);
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.logo);
        round(mark,18);bar.addView(mark,dp(36),dp(36));
        nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER_VERTICAL);nav.setPadding(dp(8),0,0,0);nav.setClipChildren(false);
        bar.setClipChildren(false);bar.addView(nav,new LinearLayout.LayoutParams(-1,dp(52)));home.addView(bar);
        // The order matters: section() and show() address these buttons by position.
        add("Filmy",()->show(0));
        add("Seriale",()->series(sort==0?1:sort));
        add("Nowe odcinki",()->series(0));
        add("Zaskocz mnie",this::surprise);
        add("Szukaj",()->show(1));add("Ulubione",()->show(2));
        nav.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        icon("‹","Poprzednia strona",()->move(-1));icon("›","Następna strona",()->move(1));
        icon("↻","Odśwież",()->{if(tab==2)return;if(loading){closeWeb();web.stopLoading();}page=first;seriesPage=seriesFirst;fetch(true);});
        icon("⋯","Otwórz serwis",()->open(url()));
        note=label("",11);note.setSingleLine();note.setPadding(dp(10),0,0,dp(3));note.setTextColor(0xffcbaab8);
        home.addView(note);
        for(int n=0;n<nav.getChildCount();n++)nav.getChildAt(n).setId(View.generateViewId());
        filmFilters=filters(orders,n->{order=n;page=first=1;show(0);});
        seriesFilters=filters(modes,this::series);
        query=new EditText(this);query.setSingleLine();query.setHint("Film lub serial • wpisz min. 3 znaki");
        query.setText(db.getString("last",""));
        query.setSelectAllOnFocus(true);
        query.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(android.text.Editable s){
                db.edit().putString("last",s.toString()).apply();
                if(tab==1)updateSearch();
            }
        });
        query.setOnEditorActionListener((v,id,e)->{
            if(grid.getChildCount()>0)grid.getChildAt(0).requestFocus();
            return true;
        });
        View.OnKeyListener down=(v,k,e)->k==KeyEvent.KEYCODE_DPAD_DOWN&&e.getAction()==KeyEvent.ACTION_DOWN&&
            filter().requestFocus();
        searchRow=new LinearLayout(this);searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.addView(query,new LinearLayout.LayoutParams(0,-2,1));
        Button speak=button("🎤  Powiedz tytuł",this::listen);speak.setOnKeyListener(down);
        query.setOnKeyListener((v,k,e)->down.onKey(v,k,e)||k==KeyEvent.KEYCODE_DPAD_RIGHT&&e.getAction()==KeyEvent.ACTION_DOWN&&
            query.getSelectionEnd()==query.length()&&speak.requestFocus());
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(dp(170),dp(40));sp.setMargins(dp(10),0,dp(5),0);
        searchRow.addView(speak,sp);home.addView(searchRow);
        query.setId(View.generateViewId());
        searchFilters=filters(foundOrders,n->{found=n;markFilters();draw();});
        query.setBackground(glass(22,0x33ffffff,0x11ffffff,0x77ffc08c));query.setPadding(dp(20),dp(8),dp(20),dp(8));
        query.setTextSize(16);query.setTextColor(0xffffffff);query.setHintTextColor(0xffdcb9c4);
        ScrollView scroll=new ScrollView(this);home.addView(scroll);
        grid=new GridLayout(this);grid.setColumnCount(6);scroll.addView(grid);
        scroll.setVerticalScrollBarEnabled(false);scroll.setClipToPadding(false);grid.setClipChildren(false);
        if(!"2".equals(imdb.getString("filmweb",""))){
            // Ask again about posters and titles stored by older versions.
            SharedPreferences.Editor again=imdb.edit().putString("filmweb","2");
            for(Map.Entry<String,?> e:imdb.getAll().entrySet())if(e.getKey().startsWith("img:")||String.valueOf(e.getValue()).endsWith("|"))again.remove(e.getKey());
            again.apply();
        }
        show(0);nav.getChildAt(0).requestFocus();
        checkUpdate();
        // Starting WebView takes long, so the saved list gets on the screen first.
        root.post(()->root.post(()->{if(isDestroyed())return;catalogue();if(tab==0||tab==3)fetch(false);offerFilm();}));
    }
    // The hidden WebView keeps a process of about 90 MB, so it goes away when a film starts or after a quiet minute; catalogue() brings it back.
    final Runnable idle=()->{if(web!=null){WebView old=web;web=null;root.removeView(old);old.destroy();}};
    void catalogue(){
        if(web!=null)return;
        web=new WebView(this);root.addView(web);web.setVisibility(View.GONE);
        web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);
        web.setWebViewClient(new WebViewClient(){
            // Android ends this process when memory runs out; without an answer it closes the app too.
            public boolean onRenderProcessGone(WebView w,RenderProcessGoneDetail d){
                if(w!=web)return true;
                boolean busy=loading||visible;
                if(busy)closeWeb();
                root.removeCallbacks(idle);idle.run();
                if(busy){restore();failed("Strona się zamknęła • Spróbuj jeszcze raz");}
                return true;
            }
            public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
                return r.isForMainFrame()&&!r.getUrl().toString().startsWith(SITE+"/");
            }
            public void onPageStarted(WebView w,String u,android.graphics.Bitmap icon){
                if(loading){
                    generation++;
                    if(!guarded)background();
                }
            }
            public void onPageFinished(WebView w,String u){
                if(!loading||!u.equals(w.getUrl()))return;
                if(guarded){
                    // Touching the check page restarts the check. It reloads by itself; look only if that never comes.
                    guarded=false;
                    int id=generation;
                    w.postDelayed(()->checkCatalog(id),60000);
                }else checkCatalog(++generation);
            }
            public void onReceivedHttpError(WebView w,WebResourceRequest r,WebResourceResponse e){
                if(!r.isForMainFrame()||!loading)return;
                for(Map.Entry<String,String> h:e.getResponseHeaders().entrySet())
                    if("cf-mitigated".equalsIgnoreCase(h.getKey())&&"challenge".equals(h.getValue())){guarded=true;reveal();waitNote();}
            }
        });
    }
    android.speech.SpeechRecognizer ear;
    AlertDialog talk;
    TextView mic,heard;
    boolean hearing;
    Runnable deaf;
    // Google's own voice window can hang without returning the text, so the app talks to the recognizer itself.
    void listen(){
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},1);
            return;
        }
        if(!android.speech.SpeechRecognizer.isRecognitionAvailable(this)){
            Toast.makeText(this,"To urządzenie nie ma wyszukiwania głosowego",Toast.LENGTH_LONG).show();return;
        }
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setGravity(Gravity.CENTER);
        box.setPadding(dp(30),dp(30),dp(30),dp(26));
        mic=label("🎤",44);mic.setGravity(Gravity.CENTER);
        heard=label("",20);heard.setGravity(Gravity.CENTER);heard.setTextColor(0xfffff6ea);heard.setPadding(0,dp(18),0,0);heard.setMinLines(2);
        box.addView(mic);box.addView(heard,-1,-2);
        talk=new AlertDialog.Builder(this).setView(box).create();
        talk.getWindow().setBackgroundDrawable(glass(26,0xfa57284f,0xfc1c0f24,AUTO));
        talk.setOnDismissListener(d->{
            root.removeCallbacks(deaf);hearing=false;talk=null;
            if(ear!=null){ear.destroy();ear=null;}
        });
        talk.setOnKeyListener((d,k,e)->{
            if(k!=KeyEvent.KEYCODE_DPAD_CENTER&&k!=KeyEvent.KEYCODE_ENTER)return false;
            if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0&&!hearing)hear();
            return true;
        });
        talk.show();talk.getWindow().setLayout(dp(520),-2);
        hear();
    }
    public void onRequestPermissionsResult(int request,String[] names,int[] results){
        if(results.length>0&&results[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)listen();
        else Toast.makeText(this,"Bez zgody na mikrofon mogę szukać tylko z klawiatury",Toast.LENGTH_LONG).show();
    }
    void hear(){
        hearing=true;
        heard.setText("Włączam mikrofon…");
        if(ear!=null)ear.destroy();
        ear=android.speech.SpeechRecognizer.createSpeechRecognizer(this);
        ear.setRecognitionListener(new android.speech.RecognitionListener(){
            String part="";
            String best(Bundle b){
                ArrayList<String> all=b==null?null:b.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION);
                return all==null||all.isEmpty()?"":all.get(0).trim();
            }
            void done(String text){
                if(talk==null)return;
                if(text.isEmpty())text=part;
                if(text.isEmpty()){heardNothing("Nic nie usłyszałem");return;}
                talk.dismiss();
                query.setText(text);query.setSelection(query.length());
            }
            public void onReadyForSpeech(Bundle b){if(talk!=null){heard.setText("Słucham… Powiedz tytuł do pilota");limit(10000);}}
            public void onBeginningOfSpeech(){}
            public void onRmsChanged(float db){
                float size=1+Math.max(0,Math.min(10,db))/20;
                if(talk!=null)mic.animate().scaleX(size).scaleY(size).setDuration(80);
            }
            public void onBufferReceived(byte[] b){}
            public void onEndOfSpeech(){if(talk!=null){if(part.isEmpty())heard.setText("Rozpoznaję…");limit(5000);}}
            public void onPartialResults(Bundle b){
                String text=best(b);
                if(talk!=null&&!text.isEmpty()){part=text;heard.setText("„"+text+"”");limit(5000);}
            }
            public void onResults(Bundle b){done(best(b));}
            public void onError(int code){
                if(talk==null)return;
                if(!part.isEmpty()){done(part);return;}
                heardNothing(code==android.speech.SpeechRecognizer.ERROR_NO_MATCH||code==android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT?"Nic nie usłyszałem":
                    code==android.speech.SpeechRecognizer.ERROR_NETWORK||code==android.speech.SpeechRecognizer.ERROR_NETWORK_TIMEOUT?"Brak połączenia z Google":
                    "Mikrofon nie działa (błąd "+code+")");
            }
            public void onEvent(int type,Bundle b){}
            // The recognizer may go silent, so whatever was heard by then counts.
            void limit(int ms){root.removeCallbacks(deaf);deaf=give;root.postDelayed(give,ms);}
            final Runnable give=()->{if(talk!=null&&hearing)done(part);};
        });
        deaf=()->heardNothing("Google nie odpowiada");
        root.postDelayed(deaf,8000);
        ear.startListening(new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE,"pl-PL")
            .putExtra(android.speech.RecognizerIntent.EXTRA_CALLING_PACKAGE,getPackageName())
            .putExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS,true));
    }
    void heardNothing(String why){
        root.removeCallbacks(deaf);
        if(talk==null)return;
        hearing=false;
        if(ear!=null)ear.cancel();
        mic.animate().scaleX(1).scaleY(1);
        heard.setText(why+"\nOK = spróbuj jeszcze raz     Wstecz = zamknij");
    }
    void checkCatalog(int id){
        if(!loading||id!=generation)return;
        String u=web.getUrl();
        if((SITE+"/").equals(u)){
            web.loadUrl(url());
            return;
        }
        // The site answers with a redirect to a random title.
        if(lucky&&u!=null&&(u.startsWith(SITE+"/film/")||u.startsWith(SITE+"/serial-online/")))detail=u;
        if(!android.net.Uri.decode(url()).equals(android.net.Uri.decode(u))){
            if(u!=null&&u.startsWith(SITE+"/")&&u.contains("__cf_chl"))web.postDelayed(()->checkCatalog(id),1500);
            else {int n=ahead;closeWeb();restore();failed(n>0?"Kolejna strona się nie wczytała • Rusz się po liście, spróbuję jeszcze raz":"Nie udało się otworzyć wybranej strony");}
            return;
        }
        web.evaluateJavascript(script,json->{
            if(!loading||id!=generation||!u.equals(web.getUrl()))return;
            if("true".equals(json)){
                if(!visible)reveal();
                waitNote();
                web.postDelayed(()->checkCatalog(id),60000);
                return;
            }
            if(detail!=null){
                if(json!=null&&json.startsWith("{"))display(json);
                else{closeWeb();restore();failed("Nie udało się otworzyć karty");}
                return;
            }
            if(tab==1&&json!=null&&json.startsWith("[")){
                results=json;
                db.edit().putString("lastResult",phrase).putString("results",json).putLong("searched",System.currentTimeMillis()).apply();
            }else if(array(json).length()==0){
                if(!visible){
                    int n=ahead;
                    closeWeb();
                    failed(tab==1?"Brak połączenia z wyszukiwarką":n>0?"Kolejna strona się nie wczytała • Rusz się po liście, spróbuję jeszcze raz":"Nie udało się pobrać listy • Wybierz ↻");
                    return;
                }
                web.postDelayed(()->checkCatalog(id),1500);
                return;
            }
            // Nothing new: leave the tiles alone.
            boolean same=(tab==0||tab==3)&&json.equals(db.getString(key(),""))&&grid.getChildCount()<=array(json).length();
            if(tab==0||tab==3){
                db.edit().putString(key(),json).putLong("t"+key(),System.currentTimeMillis()).apply();
                if(tab==3){
                    String next=array(json).optJSONArray(0).optString(6);
                    if(next.startsWith("/seriale-online/"))db.edit().putString("next"+key(),next).apply();
                }
            }
            CookieManager.getInstance().flush();
            boolean add=ahead==1;
            closeWeb();
            if(add)addPage();
            else if(same)describe();
            else{
                View at=grid.getFocusedChild();
                draw();
                View again=at==null?null:grid.findViewWithTag(at.getTag());
                if(at!=null&&grid.getChildCount()>0)(again==null?grid.getChildAt(0):again).requestFocus();
            }
        });
    }
    void background(){
        visible=false;
        if(waiting!=null)waiting.setVisibility(View.GONE);
        web.setAlpha(0f);
        web.setFocusable(false);
        web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        home.bringToFront();
        if(busy!=null)busy.bringToFront();
        if(stepView!=null)stepView.bringToFront();
        web.setVisibility(View.VISIBLE);
    }
    boolean guarded;
    TextView waiting;
    void waitNote(){
        if(waiting==null){
            waiting=label("Chwila, strona sprawdza, czy nie jesteś botem\nPoczekaj i nic nie klikaj. To potrwa do minuty, potem wszystko otworzy się samo.\nGdyby pojawiła się kratka do zaznaczenia, wybierz ją i wciśnij OK.",17);
            waiting.setGravity(Gravity.CENTER);waiting.setTextColor(0xfffff6ea);waiting.setLineSpacing(dp(5),1);
            waiting.setPadding(dp(30),dp(18),dp(30),dp(18));waiting.setBackground(glass(24,0xff57284f,0xff1c0f24,AUTO));
            FrameLayout.LayoutParams at=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);
            at.setMargins(dp(24),0,dp(24),dp(20));root.addView(waiting,at);
        }
        waiting.setVisibility(View.VISIBLE);waiting.bringToFront();
    }
    View back;
    void reveal(){
        if(home.hasFocus())back=getCurrentFocus();
        visible=true;
        web.bringToFront();
        web.setAlpha(1f);
        web.setFocusableInTouchMode(true);
        web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        web.setVisibility(View.VISIBLE);
        web.requestFocus();
    }
    void closeWeb(){
        generation++;
        loading=false;detail=null;guarded=false;ahead=0;
        if(waiting!=null)waiting.setVisibility(View.GONE);
        if(stepView!=null)stepView.setVisibility(View.GONE);
        if(busy!=null){root.removeView(busy);busy=null;}
        visible=false;
        web.setVisibility(View.GONE);
        root.removeCallbacks(idle);root.postDelayed(idle,60000);
        if(!home.hasFocus()&&!(back!=null&&back.isAttachedToWindow()&&back.requestFocus()))nav.getChildAt(section()).requestFocus();
        back=null;
    }
    String url(){
        if(detail!=null)return detail;
        if(tab==3)return seriesUrl();
        return tab==1?SITE+"/wyszukiwarka?phrase="+android.net.Uri.encode(phrase):LIST+(order==0?"":"sort:"+orderCodes[order]+"/")+(page+ahead==1?"":"?page="+(page+ahead));}
    void open(String u){
        query.removeCallbacks(search);
        catalogue();
        if(loading)closeWeb();
        root.removeCallbacks(idle);
        reveal();
        if(!u.equals(web.getUrl()))web.loadUrl(u);
    }
    long leaveUntil;
    public void onBackPressed(){
        if(player!=null){
            long now=SystemClock.uptimeMillis();
            if(marked>=0&&now>=backUntil){
                backUntil=now+4000;
                WebView w=player;
                showHint(new JSONArray());
                w.postDelayed(()->{if(player==w&&started)showHint(new JSONArray());},4050);
                return;
            }
            db.edit().remove("open").apply();releasePlayer();restore();return;
        }
        if(visible||loading){closeWeb();web.stopLoading();restore();note.setText("Powrót do katalogu");}
        else if(tab!=0)show(0);
        else if(SystemClock.uptimeMillis()<leaveUntil)super.onBackPressed();
        else{leaveUntil=SystemClock.uptimeMillis()+3000;Toast.makeText(this,"Naciśnij Wstecz jeszcze raz, aby wyjść z Oglądajki",Toast.LENGTH_SHORT).show();}
    }
    void markFilters(){
        View chosen=filter();
        for(int i=0;i<nav.getChildCount();i++)nav.getChildAt(i).setNextFocusDownId(tab==1?query.getId():chosen==null?View.NO_ID:chosen.getId());
        for(LinearLayout row:new LinearLayout[]{filmFilters,seriesFilters,searchFilters}){
            row.setVisibility(chosen!=null&&chosen.getParent()==row?View.VISIBLE:View.GONE);
            for(int i=1;i<row.getChildCount();i++){
                View chip=row.getChildAt(i);
                chip.setNextFocusUpId(tab==1?query.getId():nav.getChildAt(section()).getId());
                chip.setSelected(chip==chosen);paint(chip,chip.hasFocus());
            }
        }
    }
    void show(int t){
        query.removeCallbacks(search);
        if(loading){closeWeb();web.stopLoading();}
        boolean keepGrid=t==0&&tab==0&&page>1&&!db.contains("p"+page)&&grid.getChildCount()>0;
        tab=t;
        // The long grid survives a visit elsewhere, but not once its first page is out of date.
        if(stale(tab==3?seriesFirst:first)){page=first;seriesPage=seriesFirst;}
        markFilters();
        for(int i=0;i<6;i++){
            View item=nav.getChildAt(i);
            item.setSelected(i==section());paint(item,item.hasFocus());
        }
        // 7 and 8 turn pages, 9 refreshes; 6 is the empty space before them.
        for(int i=7;i<10;i++)nav.getChildAt(i).setVisibility(t==2||t==1&&i<9?View.GONE:View.VISIBLE);
        searchRow.setVisibility(t==1?View.VISIBLE:View.GONE);
        if(t==1){query.requestFocus();updateSearch();return;}
        if(!keepGrid)draw();
        if((t==0||t==3)&&root.isAttachedToWindow())fetch(false);
    }
    // Lists saved before the app was opened or came back count as old; the saved copy stays on the screen until the new one arrives.
    long fresh=System.currentTimeMillis(),left;
    boolean due;
    boolean stale(int n){return db.getLong("t"+key(n),0)<Math.max(fresh,System.currentTimeMillis()-DAY/2);}
    protected void onStop(){left=System.currentTimeMillis();super.onStop();}
    protected void onRestart(){
        super.onRestart();
        long now=System.currentTimeMillis();
        // After a short break a long scrolled list stays, because the new one starts from the top.
        if(now-left<600000&&(page>first||seriesPage>seriesFirst))return;
        fresh=now;due=true;renew(5);
    }
    // An open film or menu goes first; restore() calls again once the list is back.
    void renew(int tries){
        if(!due||loading||visible||player!=null||trailer!=null||!dialogs.isEmpty()||tab!=0&&tab!=3)return;
        // The network needs a few seconds after sleep.
        if(!online()&&tries>0){root.postDelayed(()->renew(tries-1),2000);return;}
        due=false;
        if(!stale(tab==3?seriesFirst:first))return;
        page=first;seriesPage=seriesFirst;fetch(false);
    }
    void fetch(boolean force){
        if((tab==0||tab==3)&&!force&&!stale(ahead+(tab==3?seriesPage:page)))return;
        catalogue();
        if(loading&&url().equals(web.getUrl())&&!force)return;
        root.removeCallbacks(idle);
        loading=true;
        generation++;
        background();
        String doing=detail!=null?"Otwieram: "+title:tab==1?"Szukam: "+phrase:(ahead>0?"Chwila, dokładam stronę ":"Wczytuję stronę ")+(ahead+(tab==3?seriesPage:page));
        note.setText(doing+"…");
        if(!lucky)step("⟳  "+doing+"…",0);
        web.loadUrl(url());
    }
    JSONArray array(String json){
        try{return new JSONArray(json);}catch(Exception e){return new JSONArray();}
    }
    void draw(){
        pictures.getQueue().clear();ratings.getQueue().clear();grid.removeAllViews();
        Set<String> seen=shown=new HashSet<>();
        if(tab==3)for(int n=seriesFirst;n<=seriesPage;n++)append(db.getString(key(n),"[]"),seen);
        else if(tab==0)for(int n=first;n<=page;n++)append(db.getString(key(n),n==1&&order==0?seed:"[]"),seen);
        else if(tab==1){
            if(phrase.length()<2){note.setText("Po 2 znakach szukam lokalnie, po 3 także w serwisie");return;}
            append(new JSONArray(hits()).toString(),seen);
        }else for(String key:db.getAll().keySet())if(key.startsWith("fav:"))append(db.getString(key,"[]"),seen);
        if(tab==0||tab==3)describe();
        else note.setText((tab==1?grid.getChildCount()==0?"Brak wyników":"Wyniki":"Ulubione")+"    •    "+grid.getChildCount()+" pozycji");
        ((ScrollView)grid.getParent()).scrollTo(0,0);
    }
    void star(String path,String name){
        if(tab==2){draw();return;}
        for(int i=0;i<grid.getChildCount();i++){
            ViewGroup b=(ViewGroup)grid.getChildAt(i);
            if(path.equals(b.getTag()))((TextView)b.getChildAt(1)).setText((db.contains("fav:"+path)?"★ ":"")+name);
        }
    }
    // The best 48 matches, the site's answer first, then put in the chosen order.
    List<JSONArray> hits(){
        Map<String,JSONArray> all=new LinkedHashMap<>();
        collect(all,results,"");
        for(String key:db.getAll().keySet())if(key.matches("p[0-9]+|[sf][0-9]+_[0-9]+"))collect(all,db.getString(key,"[]"),phrase);
        if(!db.contains("p1"))collect(all,seed,phrase);
        List<JSONArray> rows=new ArrayList<>(all.values());
        android.icu.text.RuleBasedCollator polish=(android.icu.text.RuleBasedCollator)android.icu.text.Collator.getInstance(new Locale("pl"));
        polish.setNumericCollation(true);
        Comparator<JSONArray> byName=(a,b)->polish.compare(sortName(a),sortName(b));
        // Titles without a known year go last.
        rows.sort(found==0?Comparator.comparingInt((JSONArray r)->year(r).matches("\\d{4}")?-Integer.parseInt(year(r)):0).thenComparing(byName):byName);
        return rows;
    }
    static String sortName(JSONArray row){return row.optString(0).replace("&amp;","&").replaceAll("^[^\\p{L}\\p{N}]+","");}
    // Years of series arrive after the results are drawn; sort again once all are in.
    final Runnable resort=this::resort;
    void resort(){
        if(tab!=1||found!=0||loading)return;
        if(ratings.getActiveCount()>0||!ratings.getQueue().isEmpty()){later();return;}
        // shortcut: past the first tile the order stays until the next search, so nothing moves under the cursor.
        int at=grid.indexOfChild(grid.getFocusedChild());
        if(at>0)return;
        List<JSONArray> rows=hits();
        boolean same=true;
        for(int i=0;i<Math.min(rows.size(),grid.getChildCount());i++)same&=rows.get(i).optString(1).equals(grid.getChildAt(i).getTag());
        if(same)return;
        draw();
        if(at==0&&grid.getChildCount()>0)grid.getChildAt(0).requestFocus();
    }
    void later(){grid.removeCallbacks(resort);grid.postDelayed(resort,600);}
    void collect(Map<String,JSONArray> all,String json,String part){
        JSONArray rows=array(json);
        for(int i=0;i<rows.length()&&all.size()<48;i++){
            JSONArray row=rows.optJSONArray(i);
            if(row!=null&&row.optString(1).matches("/(film|serial-online)/.*")&&row.optString(0).toLowerCase(Locale.ROOT).contains(part.toLowerCase(Locale.ROOT)))all.putIfAbsent(row.optString(1),row);
        }
    }
    void append(String json,Set<String> seen){
        JSONArray rows=array(json);
        for(int i=0;i<rows.length();i++){
            JSONArray row=rows.optJSONArray(i);if(row==null)continue;
            String name=row.optString(0),path=row.optString(1),key="fav:"+path;
            if(!(path.startsWith("/film/")||path.startsWith("/serial-online/")))continue;
            if(!seen.add(path))continue;
            boolean fav=db.contains(key);
            LinearLayout b=new LinearLayout(this);
            b.setOrientation(LinearLayout.VERTICAL);b.setPadding(dp(5),dp(5),dp(5),dp(5));
            b.setFocusable(true);b.setTag(path);
            if(filter()!=null&&grid.getChildCount()<6)b.setNextFocusUpId(filter().getId());
            b.setOnClickListener(v->{current=row;tile=v;loadDetail(path,name);});
            b.setOnLongClickListener(v->{
                if(db.contains(key))db.edit().remove(key).apply();else db.edit().putString(key,"["+row+"]").apply();
                star(path,name);return true;
            });
            ImageView image=new ImageView(this);
            round(image,15);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setImageResource(R.drawable.logo);
            int width=(getResources().getDisplayMetrics().widthPixels-dp(50))/6-dp(10);
            int posterHeight=(width-dp(10))*3/2;
            FrameLayout art=new FrameLayout(this);art.addView(image,-1,-1);
            TextView badge=label("",11);badge.setTextColor(0xffffd65c);badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            badge.setPadding(dp(7),dp(2),dp(7),dp(2));badge.setBackground(glass(9,0xe624112b,0xe624112b,0x55ffd65c));
            FrameLayout.LayoutParams corner=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.END);
            corner.setMargins(0,0,dp(5),dp(5));art.addView(badge,corner);
            b.addView(art,-1,posterHeight);
            if(series(row)){
                TextView kind=label("SERIAL",10);kind.setTextColor(0xff150a1a);kind.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                kind.setPadding(dp(7),dp(2),dp(7),dp(2));kind.setBackground(glass(9,0xffffb27a,0xffffb27a,0xffffb27a));
                FrameLayout.LayoutParams top=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);
                top.setMargins(dp(5),dp(5),0,0);art.addView(kind,top);
            }
            TextView heading=label((fav?"★ ":"")+name,13);
            heading.setGravity(Gravity.CENTER);heading.setPadding(dp(3),dp(4),dp(3),0);heading.setLines(2);heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
            b.addView(heading);
            TextView caption=label(caption(row),11);caption.setSingleLine();caption.setGravity(Gravity.CENTER);caption.setPadding(0,0,0,dp(2));
            b.addView(caption);
            rating(badge,image,name.replace("&amp;","&"),row.optString(2),series(row),()->{caption.setText(caption(row));if(tab==1)later();});
            updateBar(b,SITE+path);
            b.setOnFocusChangeListener((v,f)->{if(f&&grid.indexOfChild(b)>=grid.getChildCount()-12)grid.post(this::more);paint(b,f);heading.setTextColor(f?0xff150a1a:0xfffff4e8);caption.setTextColor(f?0xff6b2b2b:0xffffb27a);});
            paint(b,false);heading.setTextColor(0xfffff4e8);
            GridLayout.LayoutParams lp=new GridLayout.LayoutParams(GridLayout.spec(grid.getChildCount()/6),GridLayout.spec(grid.getChildCount()%6));
            lp.width=width;lp.height=posterHeight+dp(70);lp.setMargins(dp(5),dp(7),dp(5),dp(7));
            grid.addView(b,lp);
        }
    }
    protected void onPause(){
        if(talk!=null)talk.dismiss();
        if(trailer!=null)trailer.dismiss();
        savePosition();
        if(player!=null){player.evaluateJavascript("document.querySelectorAll('video').forEach(v=>v.pause())",null);player.onPause();}
        super.onPause();
    }
    protected void onResume(){super.onResume();if(player!=null)player.onResume();}
    protected void onDestroy(){unregisterReceiver(installed);if(talk!=null)talk.dismiss();if(trailer!=null)trailer.dismiss();pictures.shutdownNow();ratings.shutdownNow();releasePlayer();for(AlertDialog d:dialogs)d.dismiss();query.removeCallbacks(search);generation++;loading=false;root.removeCallbacks(idle);idle.run();super.onDestroy();}
}
