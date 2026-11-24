package simbiotics.library.models._ding;

import java.io.IOException;

/**
 * Created by jonny on 19/06/17.
 */
public class DingVisualisation {
    /** Main function - program entry - argument is the file-path to the .csv to be visualised **/
    public static void main(String[] args){
        try{
            ImageRenderer renderer = new ImageRenderer();
            renderer.mode = "figure";
            //renderer.decoder = new DingDecoder();
            renderer.decoder = new DingDecoderSimple();
            renderer.gui_builder = new DingGUI();
            renderer.addParser("token_parser", new DingTokenProcessor());
            //renderer.load("/home/jonny/project/biofilm/results/ding/20_coordinate_data.csv");
            renderer.load("/home/jonny/desktop/3000_coordinate_data.csv");
            renderer.buildGUI();
        } catch (IOException e){
            e.printStackTrace();
        }
    }
}
