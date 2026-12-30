package pl.ogladajka;

final class Version{
    // "1.10" is newer than "1.9", so parts are compared as numbers.
    static boolean newer(String there,String here){
        if(!there.matches("\\d{1,4}(\\.\\d{1,4})*"))return false;
        String[] a=there.split("\\."),b=here.split("\\.");
        for(int i=0;i<Math.max(a.length,b.length);i++){
            int x=i<a.length?Integer.parseInt(a[i]):0,y=i<b.length?Integer.parseInt(b[i]):0;
            if(x!=y)return x>y;
        }
        return false;
    }
    // Only the "- " lines of a release are meant for the user.
    static String changes(String body){
        StringBuilder out=new StringBuilder();
        for(String line:body.split("\\R"))if(line.startsWith("- "))out.append("•  ").append(line.substring(2).trim()).append('\n');
        return out.toString();
    }
}
