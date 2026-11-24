package simbiotics.utils.files;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.util.ArrayList;

/**
 * Created by jonny on 05/07/17.
 */
public class ShellTest {

    public static ArrayList<String> command(final String cmdline, final String directory){
        try{
            Process process = new ProcessBuilder(new String[]{"bash", "-c", cmdline}).redirectErrorStream(true).directory(new File(directory)).start();

            ArrayList<String> output = new ArrayList<String>();
            BufferedReader br = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line = null;
            while((line = br.readLine()) != null)
                output.add(line);

            //There should really be a timeout here.
            if(0 != process.waitFor())
                return null;

            return output;

        }catch(Exception e){
            return null;
        }
    }

    public static void main(String[] args){
        test("which bash");
        test("ls", "/home/jonny");

    }

    static void test(String cmd){
        test(cmd, ".");
    }

    static void test(String cmd, String dir){
        ArrayList<String> output = command(cmd, dir);
        if(null == output)
            System.out.println("\n\n\t\tCOMMAND FAILED: " + cmd);
        else
            for(String line : output)
                System.out.println(line);

    }
}