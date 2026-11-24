package simbiotics.library.models.dna_hydrogel.util;

import simbiotics.core.model.World;
import simbiotics.library.exporters.biofilm.height.HeightMapExporter;
import simbiotics.utils.files.Shell;

import java.io.IOException;

/**
 * Created by jonny on 05/07/17.
 */
public class ScanHeight {

    public void run(){
        Shell shell = new Shell();

        HeightMapExporter height_map = (HeightMapExporter) World.getInstance().getExporter("height_map");
        if(height_map == null){
                synchronized(World.getInstance().getDevices().values()){
                    World.getInstance().installExporter(height_map = new HeightMapExporter(100000), "height_map");
                }
        }
        height_map.init(World.getInstance().getModel());
        height_map.run();

        String file = height_map.currentFilePathAndName();
        String command = "python " + getPreviousFile(file);
        String directory = "/home/jonny/test/plotters/done/";
        shell.commandAndDisplay(command, directory);


    }

    public String getPreviousFile(String file){
        String[] tokens = file.split("_");
        int value = Integer.valueOf(tokens[tokens.length-1]);
        String previous_file = "";
        for(int i = 0; i < tokens.length -1; i++)
            previous_file += tokens[i];
        previous_file += "_"+(value-1);
        return previous_file;
    }

    public void runIt() throws IOException, InterruptedException {

    }
}
