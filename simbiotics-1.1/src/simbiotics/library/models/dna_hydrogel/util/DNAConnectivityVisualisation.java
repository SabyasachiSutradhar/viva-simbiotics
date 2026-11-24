package simbiotics.library.models.dna_hydrogel.util;

import simbiotics.library.models._ding.ImageRenderer;

import java.io.IOException;

/**
 * Created by jonny on 19/06/17.
 */
public class DNAConnectivityVisualisation {
    /** Main function - program entry - argument is the file-path to the .csv to be visualised **/
    public static void main(String[] args){
        try{
            ImageRenderer renderer = new ImageRenderer();
            renderer.mode = "figure";
            renderer.decoder = new DNAConnectivityDecoder();
            renderer.gui_builder = new DNAConnectivityGUI();
            renderer.addParser("token_parser", new DNATokenProcessor());
           // renderer.load("/home/jonny/project/biofilm/results/dna/1420_connectivity.csv");
            //renderer.load("/home/jonny/project/biofilm/results/dna_stronger/439_connectivity.csv");
            renderer.load("/home/jonny/project/biofilm/results/dna_all_data/133_connectivity.csv");
            renderer.buildGUI();
        }catch(IOException e){
            e.printStackTrace();
        }
    }
}
