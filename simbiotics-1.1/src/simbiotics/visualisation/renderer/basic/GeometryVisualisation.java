package simbiotics.visualisation.renderer.basic;

import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.utils.orientation.Axis;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.library.models._ding.ImageRenderer;
import simbiotics.loader.Loader;

import java.io.IOException;

/**
 * Created by jonny on 19/06/17.
 */
public class GeometryVisualisation {

    /** Main function - program entry - argument is the file-path to the .csv to be visualised **/
    public static void main(String[] args){
        try{
            Loader.initialise();
            SimbioticsConfig.view_height = 1000;
            SimbioticsConfig.view_width = 1000;
            ImageRenderer renderer = new ImageRenderer();
            renderer.mode = "figure";
            renderer.decoder = new GeometryDecoder();
            renderer.gui_builder = new GeometryGUI();
            renderer.addParser("token_parser", new GeometryTokenProcessor());
            renderer.load("/home/jonny/university/casestudies/cm4/images/fr0p001_len2p5.csv");
            renderer.buildGUI();
            renderer.gui.canvas.rotateAroundX(8);
            renderer.gui.canvas.setScale(2.0);
            GUIFrame.getCurrent().canvas.setCenter(Axis.X, -100);
            GUIFrame.getCurrent().canvas.setCenter(Axis.Y, -80);
            GUIFrame.getCurrent().canvas.setCenter(Axis.Z, 200);
            GUIFrame.saveScreenShot(GUIFrame.getCurrent().canvas, "results/image.png");
        }catch(IOException e){
            e.printStackTrace();
        }
    }
}
