package pl.ogladajka;
import java.util.*;
import java.util.regex.*;
import java.io.*;

// Finds a film's trailer among YouTube search results. No Android classes, so TrailerTest runs on a computer.
class Trailer {
    static final Pattern KIND=Pattern.compile(" (zwiastun\\w*|trailer|teaser) ");
    static final Pattern JUNK=Pattern.compile(" (reaction|reakcja|recenzja|review|parodia|parody|fan ?made|concept|gameplay|breakdown|omowienie|recut) ");
    static final Pattern PART=Pattern.compile(" (czesc|part|vol|volume|chapter|rozdzial|ii|iii|iv|[2-9]) ");
    static final Set<String> FILLER=new HashSet<>(Arrays.asList(("oficjalny oficjalne official pierwszy nowy new finalny final polski polska pl hd 4k uhd "+
        "film filmu movie serial serialu series sezon season original original netflix hbo max disney prime video canal apple tv the a i w z od do "+
        "kinach dubbing napisy lektor main international us uk").split(" ")));

    static String words(String s){
        s=java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT).replace("\\u0026"," ").replace("&amp;"," ").replace('ł','l'),java.text.Normalizer.Form.NFD);
        return s.replaceAll("\\p{M}","").replaceAll("[^\\p{L}\\p{N}]+"," ").trim()
            .replaceAll("\\bvolume\\b","vol").replaceAll("\\bvol 1\\b","vol i").replaceAll("\\bvol 2\\b","vol ii");
    }
    // The site's address holds both titles: /film/polish-title-original-title-year.
    static String original(String path,String name){
        String slug=words(path.substring(path.lastIndexOf('/')+1)).replaceAll(" \\d{4}$",""),own=words(name);
        return slug.startsWith(own+" ")?slug.substring(own.length()+1):"";
    }
    // Smaller is better, -1 means another film or no trailer at all.
    static int rank(String title,String name,String original,String year,boolean series,int uploaded){
        String t=" "+words(title)+" ",hit="";
        for(String n:new String[]{words(name),original})if(!n.isEmpty()&&t.contains(" "+n+" ")){hit=n;break;}
        if(hit.isEmpty()||JUNK.matcher(t).find())return -1;
        String rest=t.replace(" "+hit+" "," | ");
        if(!original.isEmpty())rest=rest.replace(" "+original+" "," ");
        Matcher kind=KIND.matcher(rest);
        if(!kind.find())return -1;
        boolean dated=false;
        String before=kind.start()>rest.indexOf('|')?rest.substring(0,kind.start()+1):rest;
        if(!series){
            Matcher y=Pattern.compile("\\b(19|20)\\d\\d\\b").matcher(rest);
            while(y.find()){
                if(!year.matches("\\d{4}")||Math.abs(Integer.parseInt(y.group())-Integer.parseInt(year))>1)return -1;
                dated=true;
            }
            if(PART.matcher(before).find()||Pattern.compile(" (czesc|part|chapter|rozdzial) ").matcher(rest).find())return -1;
        }
        int strange=0;
        for(String w:before.split(" "))if(!w.isEmpty()&&!w.equals("|")&&!w.matches("\\d+")&&!FILLER.contains(w)&&!KIND.matcher(" "+w+" ").matches())strange++;
        if(strange>(hit.contains(" ")?1:0))return -1;
        // One-word titles repeat, so without a year or the other title the upload date has to fit the film.
        boolean both=!original.isEmpty()&&!original.equals(words(name))&&t.contains(" "+original+" ")&&t.contains(" "+words(name)+" ");
        if(!series&&!dated&&!both&&!hit.contains(" ")&&(!year.matches("\\d{4}")||Math.abs(uploaded-Integer.parseInt(year))>1))return -1;
        // Polish first, then the ones with the right year in the title.
        return (rest.matches(".* (zwiastun\\w*|pl|polski|polskie|dubbing|napisy|lektor) .*")?0:2)+(dated?0:1);
    }
    // Adds the hits to four lists, best first; the first two hold Polish trailers.
    static void pick(List<List<String>> ranks,String page,String name,String original,String year,boolean series){
        String[] parts=page.split("\"videoRenderer\":");
        for(int i=1;i<parts.length;i++){
            Matcher id=Pattern.compile("\"videoId\":\"([\\w-]{11})\"").matcher(parts[i]);
            Matcher title=Pattern.compile("\"title\":\\{\"runs\":\\[\\{\"text\":\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(parts[i]);
            Matcher time=Pattern.compile("\"lengthText\":\\{.{0,200}?\"simpleText\":\"([0-6]):\\d\\d\"").matcher(parts[i]);
            if(!id.find()||!title.find()||!time.find())continue;
            Matcher age=Pattern.compile("\"publishedTimeText\":\\{\"simpleText\":\"(?:(\\d+) (?:rok|lat))?").matcher(parts[i]);
            int uploaded=!age.find()?0:Calendar.getInstance().get(Calendar.YEAR)-(age.group(1)==null?0:Integer.parseInt(age.group(1)));
            int r=rank(title.group(1),name,original,year,series,uploaded);
            if(r>=0)ranks.get(r).add(id.group(1));
        }
    }
    static List<List<String>> ranks(){
        List<List<String>> ranks=new ArrayList<>();
        for(int i=0;i<4;i++)ranks.add(new ArrayList<>());
        return ranks;
    }
    static List<String> best(List<List<String>> ranks){
        Set<String> all=new LinkedHashSet<>();
        for(List<String> r:ranks)all.addAll(r);
        return new ArrayList<>(all).subList(0,Math.min(4,all.size()));
    }
    static List<String> find(String name,String path,String year,boolean series) throws IOException{
        // Titles come as "Polish / Original"; without the second part the address may hold it.
        String[] both=name.split(" / ",2);
        name=both[0].trim();
        String original=both.length>1?words(both[1]):original(path,name),when=series?" serial":" "+year;
        List<List<String>> ranks=ranks();
        // YouTube shuffles its results, so ask twice at once before settling for an English trailer.
        String polish=name;
        java.util.concurrent.FutureTask<String> second=new java.util.concurrent.FutureTask<>(()->search(polish+" zwiastun PL"+when));
        new Thread(second).start();
        pick(ranks,search(name+when+" zwiastun"),name,original,year,series);
        if(ranks.get(0).isEmpty()&&ranks.get(1).isEmpty())try{pick(ranks,second.get(),name,original,year,series);}
        catch(InterruptedException|java.util.concurrent.ExecutionException ignored){}
        if(best(ranks).size()<2)pick(ranks,search((original.isEmpty()?name:original)+(series?" series":when)+" trailer"),name,original,year,series);
        return best(ranks);
    }
    static String search(String text) throws IOException{
        java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL("https://www.youtube.com/results?search_query="+java.net.URLEncoder.encode(text,"UTF-8")).openConnection();
        c.setConnectTimeout(8000);c.setReadTimeout(12000);
        c.setRequestProperty("User-Agent","Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36");
        c.setRequestProperty("Accept-Language","pl");
        c.setRequestProperty("Cookie","SOCS=CAI"); // "Reject all" on the cookie question, which would otherwise replace the results.
        // Plain copying: a Scanner takes seconds on a TV box for a page this big.
        try(InputStream in=c.getInputStream()){
            ByteArrayOutputStream all=new ByteArrayOutputStream(1<<21);
            byte[] part=new byte[1<<16];
            for(int n;(n=in.read(part))>0;)all.write(part,0,n);
            return all.toString("UTF-8");
        }
        finally{c.disconnect();}
    }
}
