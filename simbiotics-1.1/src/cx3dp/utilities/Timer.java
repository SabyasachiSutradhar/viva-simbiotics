/*
 * Copyright (c) 2017. Simbiotics is distributed under the GNU General Public License version 3.
 *
 * Software developed by Jonathan Naylor, utilising a module from the Cx3Dp program.
 */

package cx3dp.utilities;

import cx3dp.gui.simulation.OutD;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class Timer {

    private static int timestage;
    private static long total;
    private static long startingTime;

    private static HashMap<String, Long> addedup = new HashMap<String, Long>();
    private static ArrayList<String> temp = new ArrayList<String>();


    public synchronized static void startRound(){
        clearAll();
        startingTime = System.currentTimeMillis();
    }

    public synchronized static void stopRound(){
        timestage++;
        total = System.currentTimeMillis() - startingTime;
        preparePrint();
    }

    public static TimeToken start(String name){
        TimeToken s = new TimeToken(timestage, name);
        s.init();
        return s;
    }

    public static double getAllTimersTime(){
        double total_time = 0;
        for(Map.Entry<String, Long> timer : addedup.entrySet()){
            total_time += getTimerTime(timer.getKey());
        }
        return total_time;
    }

    public static void stop(TimeToken t){
        if(t.isValid(timestage)){

            long last = 0;


            // (jonny @ 28 may 2016 : look into why cx3d guys wrote this mess....
            //
            /*if(addedup.containsKey(t.getTimerName()))
			{
				if(addedup==null)
				{
					System.out.println("asdfasfa");
				}
				if(t==null)
				{
					System.out.println("awwerre");
				}
				if(t.getTimerName()==null)
				{
					System.out.println("awwwww");
				}
				try
				{
					last = addedup.get(t.getTimerName());
				}
				catch (Exception e) {
	
				}
			}*/
            addedup.put(t.getTimerName(), last + t.elapsedtime());
            t.setInvalid();
        }else{
            OutD.println("timetoken invalid!!");
        }
    }

    public synchronized static long getLastTotal(){
        return total;
    }

    public synchronized static void printPercentages(){
        OutD.println("Recorded times:");
        for(String s : temp){
            OutD.print(s);
        }

    }

    public static void clearAll(){
        for(String k : addedup.keySet())
            addedup.put(k, 0L);
    }

    public static synchronized ArrayList<String> getTimerStringInfo(){
        return temp;
    }

    public static void preparePrint(){
        temp.clear();
        for(String key : addedup.keySet()){
            if(!key.contains("*")){
                double precent = 100.0 / total * addedup.get(key);
                temp.add(String.format(key + " : %2.2f%n", precent) + "%    t:" + addedup.get(key));
            }
        }
        minius("search", "searchrange");
        minius("searchrange", "visit");
        plus(new String[]{"prefetch", "physics", "bio", "apply"});
        plus(new String[]{"allinone", "apply changes"});
        //		realation("prefetch1*","prefetch");
        //		realation("phys1*","physics");
        //		realation("bio1*","bio");
        //		realation("apply1*","apply");
        //		realation("genmarg1*","genmarg");
    }

    private static void minius(String key1, String key2){
        if(!addedup.containsKey(key1)) return;
        if(!addedup.containsKey(key2)) return;
        double abs = (addedup.get(key1) - addedup.get(key2));
        double precent = 100.0 / total * abs;
        temp.add(String.format(key1 + "-" + key2 + " : %2.2f%n", precent) + "%    t:" + abs);
    }

    private static void realation(String key1, String key2){
        if(!addedup.containsKey(key1)) return;
        if(!addedup.containsKey(key2)) return;
        double a = addedup.get(key1);
        double b = addedup.get(key2);
        double abs = (a / b);
        temp.add(String.format(key1 + "/" + key2 + " : %2.2f%n", abs));
    }

    private static void plus(String[] keys){
        int abs = 0;
        String s = "";
        for(int i = 0; i < keys.length; i++){
            if(!addedup.containsKey(keys[i])) return;
            s += keys[i] + ",";
            abs += addedup.get(keys[i]);
        }
        double precent = 100.0 / total * abs;
        temp.add(String.format(s + " : %2.2f%n", precent) + "%    t:" + abs);
    }


    public static double getTimer(String key){
        double time = 0;
        if(addedup.containsKey(key))
            time = addedup.get(key);
        return 100.0 / total * time;
    }

    public static double getTimerTime(String string){
        return addedup.get(string);
    }
}

