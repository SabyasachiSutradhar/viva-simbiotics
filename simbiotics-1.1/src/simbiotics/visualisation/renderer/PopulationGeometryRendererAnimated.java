
/* Copyright (C) 2016-2017  Jonathan Naylor
School of Computing Science, Newcastle University

This file is part of the Simbiotics simulation platform.

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
more details: http://www.gnu.org/licenses/gpl.html */

package simbiotics.visualisation.renderer;

import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.library.devices.video.CameraAnimated;
import simbiotics.visualisation.renderer.cellparsers.iProcessor;
import simbiotics.library.structures.Pair;
import simbiotics.utils.tools.model_encoding.CellEncoding;
import simbiotics.utils.tools.model_encoding.Encoding;
import simbiotics.utils.tools.model_encoding.PopulationEncoding;
import simbiotics.plugs.interfaces.iEncoding;
import simbiotics.utils.tools.token_processor.TokensGeometryToCellImage;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * Created by jonny on 02/04/16.
 */
public class PopulationGeometryRendererAnimated {

    /** Main function - program entry - argument is the file-path to the .csv to be visualised **/
    public static void main(String[] args){
        try{
            renderer = new PopulationGeometryRendererAnimated();
//            renderer.load(args[0]);

            /** PARSERS */

            //renderer.start = 1;
            //renderer.end = 16;
            //renderer.directory = "/home/jonny/desktop/tmp/pulse/";

            //renderer.start = 1;
            //renderer.end = 87;
            //renderer.directory = "/home/jonny/project/biofilm/results/FORMATION/pattern1/";

            //renderer.start = 1;
            //renderer.end = 12;
            //renderer.directory = "/home/jonny/project/biofilm/results/FORMATION/radial/pulse1/";

            //renderer.start = 1;
            //renderer.end = 39;
            //renderer.directory = "/home/jonny/project/biofilm/results/FORMATION/linear/pulse1/";

            /** LINEAR PULSE **/
            /*renderer.start = 1;
            renderer.end = 100;
            renderer.interval = 1;
            renderer.animate = true;
            renderer.sleep_time = 250;
            renderer.directory = "/home/jonny/project/biofilm/results/FORMATION/linear/pulse2/";*/


            /** COLONY PULSE **/
            /*renderer.start = 1;
            renderer.end = 100;
            renderer.interval = 1;
            renderer.animate = true;
            renderer.sleep_time = 250;
            renderer.directory = "/home/jonny/project/biofilm/results/FORMATION/colony_spread1/";*/

            /** RADIAL PULSE - diamondish **/
           /* renderer.start = 10;
            renderer.end = 100;
            renderer.interval = 1;
            renderer.animate = true;
            renderer.sleep_time = 250;
            renderer.directory = "/home/jonny/project/biofilm/results/FORMATION/radial/pulse2/";*/

           /* renderer.start = 10;
            renderer.end = 100;
            renderer.interval = 1;
            renderer.animate = true;
            renderer.sleep_time = 250;
            renderer.directory = "/home/jonny/project/biofilm/results/FORMATION/linear/pulse1_diff1p0/";*/

           /* renderer.start = 1;
            renderer.end = 75;
            renderer.interval = 1;
            renderer.animate = true;
            renderer.sleep_time = 250;
            renderer.directory = "/home/jonny/project/biofilm/results/FORMATION/colony_spread3/";*/

           /* renderer.start = 1;
            renderer.end = 22;
            renderer.interval = 1;
            renderer.animate = true;
            renderer.sleep_time = 250;
            renderer.directory = "/home/jonny/project/biofilm/results/FORMATION/pattern/colony1/";*/


            /*renderer.start = 1;
            renderer.end = 77;
            renderer.interval = 1;
            renderer.animate = true;
            renderer.sleep_time = 200;
            renderer.directory = "/home/jonny/project/biofilm/results/biofilms/biofilm_new/";*/

            /*renderer.start = 1;
            renderer.end = 100;
            renderer.interval = 1;
            renderer.animate = true;
            renderer.sleep_time = 200;
            renderer.directory = "/home/jonny/project/biofilm/results/FORMATION/colony_spread4/";*/

            /** videos: COLONY PATTERN DEPTH 6 **/
            /*renderer.start = 1;
            renderer.end = 50;
            renderer.interval = 1;
            renderer.animate = true;
            renderer.sleep_time = 200;
            renderer.directory = "/home/jonny/project/biofilm/results/FORMATION/pattern/FORM_colonypattern/";*/

            renderer.start = 1;
            renderer.end = 38;
            renderer.interval = 1;
            renderer.animate = true;
            renderer.sleep_time = 200;
            renderer.directory = "/home/jonny/project/biofilm/results/FORMATION/pattern/FORM_colonypattern_highdiff2/";

            /*renderer.start = 1;
            renderer.end = 19;
            renderer.interval = 1;
            renderer.animate = true;
            renderer.sleep_time = 200;
            renderer.directory = "/home/jonny/project/biofilm/results/FORMATION/pattern/nothreshold_new/";*/

            /*
            renderer.start = 1;
            renderer.end = 16;
            renderer.interval = 1;
            renderer.animate = true;
            renderer.sleep_time = 200;
            renderer.directory = "/home/jonny/project/biofilm/results/FORMATION/pattern/nothreshold/";*/

            /*renderer.start = 1;
            renderer.end = 80;
            renderer.interval = 1;
            renderer.animate = true;
            renderer.sleep_time = 200;
            renderer.directory = "/home/jonny/project/biofilm/results/biofilms/biofilm_new2/";*/

            renderer.loadAnimation("geometry_image.csv");
            renderer.bufferArrays();
            renderer.bufferCapsules();
            renderer.buildGUI();
            World.pause(0000);
            renderer.buildCamera();
            renderer.run();
        } catch (IOException e){
            e.printStackTrace();
        }
    }
    public static PopulationGeometryRendererAnimated renderer;

    public static ArrayList<PopulationEncoding> population_encoding;
    public GUIFrame gui;
    public double[] world_min;
    public double[] world_max;
    private HashMap<String, iProcessor> parsers;
    private ArrayList<iProcessor> modifiers;
    public String mode;
    public static String directory;
    public static int start;
    public static int end;
    public static int current;
    public static int interval = 1;
    public static boolean animate = true;
    public static long sleep_time = 250;


    public static CameraAnimated camera;

    /** Constructor **/
    public PopulationGeometryRendererAnimated(){}

    public static ArrayList<HashMap<Integer, CellEncoding>> capsule_parts = new ArrayList<>();
    public static ArrayList<HashMap<Integer, Pair<CellEncoding, CellEncoding>>> capsules = new ArrayList<>();
    public static ArrayList<PopulationEncoding> current_encoding = new ArrayList<>();

    public static HashMap<Integer, iEncoding> cells = new HashMap<>();
    public static ArrayList<HashMap<Long, double[]>> positions = new ArrayList<>();

    public void buildCamera(){
        camera = new CameraAnimated("results/vid.avi", 1);
        camera.setFrame(gui);
        camera.setFrameRate(10);
    }

    public void bufferArrays(){
        for(int i = 0; i < end - start; i++){
            capsule_parts.add(new HashMap<Integer, CellEncoding>());
            capsules.add(new HashMap<Integer, Pair<CellEncoding, CellEncoding>>());
            current_encoding.add(new PopulationEncoding());
            positions.add(new HashMap<Long, double[]>());
        }
    }
    public void run(){
        current = 0;

        if(!animate)
            return;
        if(camera != null)
            camera.start();

        while(current < end - start - interval){
            iterate(interval);
            try{
                GUIFrame.getCurrent().repaint();
                Thread.sleep(sleep_time);
            }catch(InterruptedException e){
                e.printStackTrace();
            }
        }
        while(current > 1){
            iterate(-interval);
            try{
                GUIFrame.getCurrent().repaint();
                Thread.sleep(sleep_time);
            }catch(InterruptedException e){
                e.printStackTrace();
            }
        }
        if(camera != null)
            camera.stop();
        else
            run();

    }
    public static void iterate(int i){
        current += i;
        System.out.println("current: " + current);
        if(camera != null)
            camera.run();
    }
    public static HashMap<Long, double[]> getCurrentPositions(){
        return positions.get(current);
    }
    public static PopulationEncoding getCurrentEncoding(){
        return current_encoding.get(current);
    }

    /** Load a given .csv file and visualise it **/
    public ArrayList<PopulationEncoding> loadAnimation(String file_name) throws IOException{
        population_encoding = new ArrayList();

        mode = "figure";
        addParser("token_parser", new TokensGeometryToCellImage());

        for(int i = start; i < end; i++){

            String current_file_name = directory+i+"_"+file_name;
            PopulationEncoding pop_encoding = new PopulationEncoding();
            population_encoding.add(pop_encoding);
            try(BufferedReader reader = new BufferedReader(new FileReader(current_file_name))){

                // read in world min [skip first line ("world min:")]
                reader.readLine();
                String line = reader.readLine();
                String[] tokens = line.split(",");
                world_min = new double[]{Double.parseDouble(tokens[0]), Double.parseDouble(tokens[1]), Double.parseDouble(tokens[2])};

                // read in world max [skip first line ("world max:")]
                reader.readLine();
                line = reader.readLine();
                tokens = line.split(",");
                world_max = new double[]{Double.parseDouble(tokens[0]), Double.parseDouble(tokens[1]), Double.parseDouble(tokens[2])};

                reader.readLine();
                reader.readLine();
                line = reader.readLine();

                while(line != null){
                    tokens = line.split(",");

                    // parse tokens into cell instance
                    iEncoding instance = (iEncoding) parsers.get("token_parser").parse(tokens);

                    // filter out certain cells using the cell parser
                    if(filterCellData(instance)){

                        // for all filtered cells, apply other parsers
                        if(modifiers != null)
                            for(iProcessor modifier : modifiers)
                                modifier.parse(instance);

                        // add the instance to the population
                        pop_encoding.addInstance(instance);
                    }

                    line = reader.readLine();
                }
            }
        }
        return population_encoding;
    }

    public boolean filterCellData(iEncoding cell_data){
        return !parsers.containsKey("cell_parser") ? true : (boolean)parsers.get("cell_parser").parse(cell_data);
    }

    public void storeCapsulePart(CellEncoding capsule_part, int index){
        int agent_id = Integer.valueOf((String) capsule_part.getData("agent_id"));

        if(capsule_part.getData("body_type").equals("singular")){
            iEncoding singular = new Encoding();
            singular.addData("cell", capsule_part);
            singular.addData("body_type", "singular");
            current_encoding.get(index).addInstance(singular);
        }else{
            CellEncoding other_capsule_part = capsule_parts.get(index).get(agent_id);
            if(other_capsule_part != null){
                capsules.get(index).put(agent_id, new Pair(capsule_part, other_capsule_part));
                iEncoding capsular = new Encoding();
                capsular.addData("agent_id", agent_id);
                capsular.addData("part1", capsule_part);
                capsular.addData("part2", other_capsule_part);
                capsular.addData("body_type", "capsular");
                current_encoding.get(index).addInstance(capsular);
            }else
                capsule_parts.get(index).put(agent_id, capsule_part);
        }
    }

    public void bufferCapsules(){
        for(int i = 0; i < end - start; i++){
            HashMap<Long, CellEncoding> encoding = population_encoding.get(i).getCastedInstances();

            for(int j = 0; j < encoding.size(); j++){
                CellEncoding capsule_part = encoding.get(j);
                if(capsule_part == null)
                    continue;
                storeCapsulePart(capsule_part, i);
            }
        }

    }

    /** Generate the GUI **/
    public void buildGUI(){
        ColourSchemeManager.loadDefault();
      //  ColourSchemeManager.loadScheme(mode.equals("figure") ? "light" : "dark");
        ColourSchemeManager.loadScheme("matrix");

        // create the GUI and make it visible
        gui = new GUIFrame();
        gui.setVisible(true);

        // add the bacteria drawer
        gui.addDrawer(new BoundaryDrawerStatic(world_min, world_max), true);
        //gui.addDrawer(new BacteriaDrawerStatic(), true);
        gui.addDrawer(new GeometryDrawerStaticAnimated(), true);
        //gui.addDrawer(new SliceDrawerStatic(), true);

        // position the GU
        GUIFrame.getCurrent().canvas.setCenter(Axis.X, -150);
        GUIFrame.getCurrent().canvas.setCenter(Axis.Y, -250);
        GUIFrame.getCurrent().canvas.setRotationAroundX(90);
        GUIFrame.getCurrent().canvas.setScale(8.0);
        GUIFrame.getCurrent().setSize(1280, 1280);
    }

    public void addParser(String parser_id, iProcessor parser){
        if(parsers == null)
            parsers = new HashMap<>();
        parsers.put(parser_id, parser);
    }

    public void addModifier(iProcessor parser){
        if(modifiers == null)
            modifiers = new ArrayList<>();
        modifiers.add(parser);
    }
}
