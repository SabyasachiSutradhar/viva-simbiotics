package simbiotics.utils.files;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;

/**
 * Created by jonny on 05/07/17.
 */
public class Shell {

    public ArrayList<String> command(final String cmdline, final String directory){
        try{
            Process process = new ProcessBuilder(new String[]{"bash", "-c", cmdline}).redirectErrorStream(true).directory(new File(directory)).start();

            ArrayList<String> output = new ArrayList<>();
            BufferedReader br = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line = null;
            while((line = br.readLine()) != null)
                output.add(line);

            //There should really be a timeout here.
            if(0 != process.waitFor()){
                System.out.println("Shell.command() : timed out!");
                return null;
            }

            return output;

        }catch(Exception e){
            System.out.println("Shell.command() : Error!");
            return null;
        }
    }

    public void commandAndDisplay(String cmd){
        commandAndDisplay(cmd, ".");
    }
    public void commandAndDisplay(String cmd, String dir){
        ArrayList<String> output = command(cmd, dir);
        if(null == output)
            System.out.println("Shell.commandAndDisplay() : Error!");
        else
            for(String line : output)
                System.out.println(line);
    }
}