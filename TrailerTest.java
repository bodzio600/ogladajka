package pl.ogladajka;
// Run: bash test-trailer.sh          Live search: bash test-trailer.sh "Title" /film/address 2021
class TrailerTest {
    static void is(boolean good,String title,String name,String path,String year){
        int r=Trailer.rank(title,name,Trailer.original(path,name),year,path.startsWith("/serial"),2021);
        if(r>=0!=good)throw new AssertionError(title+" -> "+r);
    }
    public static void main(String[] a) throws Exception{
        String[][] versions={{"1.10","1.9","y"},{"1.8","1.7","y"},{"2","1.9","y"},{"1.7.1","1.7","y"},{"1.7","1.7","n"},{"1.7.0","1.7","n"},{"1.6","1.7","n"},{"1.8-beta","1.7","n"},{"","1.7","n"}};
        for(String[] v:versions)if(Version.newer(v[0],v[1])!=v[2].equals("y"))throw new AssertionError(v[0]+" / "+v[1]);
        if(!Version.changes("Wstęp\r\n- jeden\r\n- dwa\n\nkoniec").equals("•  jeden\n•  dwa\n"))throw new AssertionError("changes");
        if(a.length==3){System.out.println(a[0]+": "+Trailer.find(a[0],a[1],a[2],a[1].startsWith("/serial")));return;}
        String d="/film/diuna-dune-2021",j="/film/jumanji-1995",n="/film/nimfomanka-czesc-2-nymphomaniac-vol-ii-2013";
        is(true,"Diuna | Oficjalny zwiastun","Diuna",d,"2021");
        is(true,"Dune (2021) Official Trailer #2","Diuna",d,"2021");
        is(false,"Syreny | Oficjalny zwiastun | Netflix","Syreny","/film/syreny-sirens-1994","1994");
        is(true,"Sirens - Syreny | zwiastun","Syreny","/film/syreny-sirens-1994","1994");
        is(false,"Diuna: Część druga - Oficjalny zwiastun #2 PL","Diuna",d,"2021");
        is(false,"Dune (1984) Trailer","Diuna",d,"2021");
        is(false,"Diuna - recenzja, zwiastun","Diuna",d,"2021");
        is(false,"Diuna - cały film","Diuna",d,"2021");
        is(false,"Jumanji: Przygoda w dżungli - zwiastun","Jumanji",j,"1995");
        is(true,"Jumanji (1995) - Trailer","Jumanji",j,"1995");
        is(true,"Nymphomaniac Vol. II Official Trailer","Nimfomanka Część 2",n,"2013");
        is(true,"Nymphomaniac: Volume 2 (2013) Trailer","Nimfomanka Część 2",n,"2013");
        is(false,"Nymphomaniac: Volume I Trailer","Nimfomanka Część 2",n,"2013");
        is(true,"Ranczo | sezon 3 | zwiastun","Ranczo","/serial-online/1/ranczo","Serial");
        String v="\"videoRenderer\":{\"videoId\":\"%s\",\"title\":{\"runs\":[{\"text\":\"%s\"}]},\"lengthText\":{\"simpleText\":\"%s\"}}";
        String page=String.format(v,"aaaaaaaaaaa","Dune (2021) Trailer","2:10")+String.format(v,"bbbbbbbbbbb","Diuna zwiastun polski 2021","2:10")+String.format(v,"ccccccccccc","Diuna zwiastun","1:52:10");
        java.util.List<java.util.List<String>> ranks=Trailer.ranks();
        Trailer.pick(ranks,page,"Diuna","dune","2021",false);
        if(!Trailer.best(ranks).toString().equals("[bbbbbbbbbbb, aaaaaaaaaaa]"))throw new AssertionError("order");
    }
}
