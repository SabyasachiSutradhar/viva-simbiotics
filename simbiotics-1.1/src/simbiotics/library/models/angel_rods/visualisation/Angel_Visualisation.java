package simbiotics.library.models.angel_rods.visualisation;

import simbiotics.visualisation.renderer.PopulationGeometryRenderer;


/**
 * Created by jonny on 19/06/17.
 */
public class Angel_Visualisation {
    /** Main function - program entry - argument is the file-path to the .csv to be visualised **/
    public static void main(String[] args){
        try{
            PopulationGeometryRenderer renderer = new PopulationGeometryRenderer();

            // HILL
            //renderer.load("/home/jonny/university/casestudies/colony/prototype3/g0p1_f1_3/25_geometry_image.csv");

            // SMALL PILE
            //renderer.load("/home/jonny/university/casestudies/colony/prototype3/g0p1_f10_2/25_geometry_image.csv");

            // BIG PILE
            //renderer.load("/home/jonny/university/casestudies/colony/prototype3/run2/28_geometry_image.csv");

            // 2ND LAYER UNEVEN
            //renderer.load("/home/jonny/university/casestudies/colony/prototype3/g10_f10/25_geometry_image.csv");

            // 2 LAYERS
            //renderer.load("/home/jonny/university/casestudies/colony/prototype3/g1_f1/22_geometry_image.csv");


            //renderer.load("/home/jonny/university/casestudies/colony/prototype2/g0p2_f4_2/geometry_image.csv");

            //renderer.load("/home/jonny/university/casestudies/colony/prototype3/g0p1_f1/25_geometry_image.csv");
            //renderer.load("/home/jonny/university/casestudies/colony/prototype3/g0p1_f1_2/25_geometry_image.csv");

            //renderer.load("/home/jonny/university/casestudies/colony/prototype3/g10_f10/25_geometry_image.csv");

            //renderer.load("/home/jonny/university/casestudies/colony/prototype3/g10_f1/25_geometry_image.csv");

            //renderer.load("/home/jonny/university/casestudies/colony/prototype3/g0p1_f10/25_geometry_image.csv");
            //renderer.load("/home/jonny/university/casestudies/colony/prototype3/g0p1_f10_3/25_geometry_image.csv");
            //renderer.load("/home/jonny/university/casestudies/colony/prototype3/g0p1_f10_4/25_geometry_image.csv");

            //renderer.load("/home/jonny/university/casestudies/colony/prototype3/g1_f10/23_geometry_image.csv");
            // renderer.load("/home/jonny/university/casestudies/colony/prototype3/g5_f10/23_geometry_image.csv");

            renderer.load("/home/jonny/project/biofilm/gui/results/geometry_image.csv");

            renderer.bufferCapsules();
            renderer.buildGUI();
        } catch (Exception e){
            e.printStackTrace();
        }
    }
}
