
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

import simbiotics.core.engine.SimbioticsConfig;
import simbiotics.utils.orientation.Axis;
import simbiotics.visualisation.graphics.render.ColourSchemeManager;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.visualisation.renderer.cellparsers.iProcessor;
import simbiotics.library.structures.Pair;
import simbiotics.utils.tools.model_encoding.CellEncoding;
import simbiotics.utils.tools.model_encoding.PopulationEncoding;
import simbiotics.plugs.interfaces.iEncoding;
import simbiotics.utils.tools.token_processor.TokensGeometryToCellImage;

import java.awt.*;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * Created by jonny on 02/04/16.
 */
public class PopulationGeometryRenderer {

    /** Main function - program entry - argument is the file-path to the .csv to be visualised **/
    public static void main(String[] args){
        try{
            PopulationGeometryRenderer renderer = new PopulationGeometryRenderer();
//            renderer.load(args[0]);

            /** PARSERS */


            //renderer.load("/home/jonny/project/biofilm/results/geometry_image.csv");
            //renderer.load("/home/jonny/simbiotics/release1/images/colony_of_rods_1.csv");

            //renderer.load("/home/jonny/population_image.csv");
            //renderer.load("/home/jonny/project/results/0_population_image.csv");
            //renderer.load("/home/jonny/waleed_hold/wed_1_jun_new_joys_noeps_staticgrowth_small/0_0_4_population_image.csv");
            //renderer.load("/home/jonny/waleed_hold/wed_1_jun_new_wal_small_sg_timestep/0_0_69_population_image.csv");
            //renderer.load("/home/jonny/waleed_hold/thu_2_jun_new_joys_small_noeps_staticgrowth/0_0_5_population_image.csv"); // YOUNG BIOFILM
            //renderer.load("/home/jonny/waleed_hold/wed_1_jun_new_wal_small_mixed_timestep/0_0_58_population_image.csv"); // MIXED AGGREGATES
            //renderer.load("/home/jonny/waleed_hold/tue_7_jun_joys_sameaslaptop/fresh_joys_verysmall_timestep_sameaslaptop/0_0_4_population_image.csv");
            // renderer.load("/home/jonny/waleed_hold/tue_7_jun_joys_sameaslaptop/fresh_joys_verysmall_timestep_sameaslaptop_2/0_0_4_population_image.csv");
            //renderer.load("/home/jonny/cluster_data/biofilm_rerun_wt/5_population_image.csv");
            //renderer.load("/home/jonny/cluster_data/biofilm_k50/5_population_image.csv");
            //renderer.load("/home/jonny/cluster_data/rerun_biofilm_k5_ps50_smaller/17_population_image.csv");
            // renderer.load("/home/jonny/cluster_data/1_agg_prev/dental_nonspecific_k50/90_population_image.csv");
            //renderer.load("/home/jonny/project/results/sackville_50_population_image_data.csv");
            //renderer.load("/home/jonny/desktop/71_population_image_data.csv");
            //renderer.load("/home/jonny/cluster/stresstests/firstround/capsules/geometry_imaging/48h/colony_1node/4_geometry_image.csv");
            // renderer.load("/home/jonny/cluster/randomtests/vertical_biofilms/attempt1/44_geometry_image.csv");
            // renderer.load("/home/jonny/cluster/stresstests/firstround/capsules/geometry_imaging/48h/fixed/colony_1node/GEOMETRY_IMAGE_4300.csv");


            //renderer.load("/home/jonny/cluster/artwork/capsule_colonies/48h/48h_fixed/colony_1node/10_geometry_image.csv");
            //renderer.load("/home/jonny/cluster/stresstests/firstround/capsules/geometry_imaging/fresh/fresh_2/23_geometry_image.csv");
            // renderer.load("/home/jonny/cluster/stresstests/caps_vs_sphs/test2/capsule_3d_basic_2complex/20_geometry_image.csv");
            //renderer.load("/home/jonny/cluster/stresstests/firstround/capsules/geometry_imaging/48h_round2/colony2_node/6_geometry_image.csv");
            //renderer.load("/home/jonny/cluster/artwork/capsule_colonies/48h/fixed/colony_2node/8_geometry_image.csv");


            //renderer.load("/home/jonny/waleed_hold/tue_5_jul_dental_k100_m100_f1/20_population_image.csv");
            //renderer.load("/home/jonny/waleed_hold/tue_5_jul_dental_k30_m10_f5/153_population_image.csv");
            //renderer.load("/home/jonny/population_image.csv");
            //renderer.load("/home/jonny/2_population_image_bro.csv");
            //renderer.load("/home/jonny/project/biofilm/results/3_population_image.csv");
            //renderer.load("/home/jonny/test/random_data/70_population_image.csv");
            //renderer.load("/home/jonny/waleed_hold/mon_23_may_joy_pga/0_0_population_image.csv");
           // renderer.load("/home/jonny/university/casestudies/colony/prototype2/test1/geometry_image.csv");
            //renderer.load("/home/jonny/desktop/28_geometry_image_2.csv");
            //renderer.load("/home/jonny/desktop/26_geometry_image.csv");
           // renderer.load("/home/jonny/desktop/test_image.csv");
           // renderer.load("/home/jonny/university/casestudies/colony/prototype2/g0p2_f4_2/geometry_image.csv");
           // renderer.load("results/geometry_image.csv");
           // renderer.load("/home/jonny/desktop/tmp/geometry_images/18_geometry_image.csv");
           // renderer.load("/home/jonny/desktop/tmp/geometry_images/23_geometry_image.csv");
            //renderer.load("/home/jonny/desktop/2_geometry_image.csv");
            renderer.load("/home/jonny/university/casestudies/cm4/images/fr0p5_len1p0.csv");
            //renderer.load("/home/jonny/project/biofilm/results/FORMATION/test/geometry_image.csv");
            //renderer.load("/home/jonny/project/biofilm/results/colony_examples/2/2_geometry_image.csv");
            renderer.bufferCapsules();
            renderer.buildGUI();
        } catch (IOException e){
            e.printStackTrace();
        }
    }

    public static PopulationEncoding population_encoding;
    public GUIFrame gui;
    public double[] world_min;
    public double[] world_max;
    private HashMap<String, iProcessor> parsers;
    private ArrayList<iProcessor> modifiers;
    public String mode;

    /** Constructor **/
    public PopulationGeometryRenderer(){}

    public static HashMap<Integer, CellEncoding> capsule_parts = new HashMap<>();
    public static HashMap<Integer, Pair<CellEncoding, CellEncoding>> capsules = new HashMap();

    /** Load a given .csv file and visualise it **/
    public PopulationEncoding load(String file_name) throws IOException{
        population_encoding = new PopulationEncoding();

        mode = "figure";
        //addParser("token_parser", new TokensToCellImage());
        addParser("token_parser", new TokensGeometryToCellImage());

        //  renderer.addParser("cell_parser", new ColourProcessor(new Color(211, 255, 119, 50)));
        //addParser("token_parser", new TokensToCellImage());
        //renderer.addModifier(new PropertyChanger("colour", new Color(211, 255, 119, 50), new Color(100, 50, 220, 50)));
        //renderer.addModifier(new PropertyChanger("radius", 0.5, 0.1));
        //addModifier(new PropertyChanger("cell_type", "species_a", "colour", new Color(144, 27, 78, 30)));
        //addModifier(new PropertyChanger("cell_type", "species_b", "colour", new Color(29, 42, 200, 200)));
        // renderer.addModifier(new PropertyChanger("agent_type", "eps", "colour", ));

      //  addModifier(new PropertyChanger("pressure", "colour", new PressureToColourModulator(100)));


        try(BufferedReader reader = new BufferedReader(new FileReader(file_name))){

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
                iEncoding instance = (iEncoding)parsers.get("token_parser").parse(tokens);

                // filter out certain cells using the cell parser
                if(filterCellData(instance)){

                    // for all filtered cells, apply other parsers
                    if(modifiers != null)
                        for(iProcessor modifier : modifiers)
                            modifier.parse(instance);

                    // add the instance to the population
                    population_encoding.addInstance(instance);
                }

                line = reader.readLine();
            }
        }
        return population_encoding;
    }

    public boolean filterCellData(iEncoding cell_data){
        return !parsers.containsKey("cell_parser") ? true : (boolean)parsers.get("cell_parser").parse(cell_data);
    }

    public void storeCapsulePart(CellEncoding capsule_part){
        int agent_id = Integer.valueOf((String) capsule_part.getData("agent_id"));
        CellEncoding other_capsule_part = capsule_parts.get(agent_id);
        if(other_capsule_part != null){
            capsules.put(agent_id, new Pair(capsule_part, other_capsule_part));

           /* // TEMPORARY -- DO THE COLOUR CORRECTION FOR COMBINED PRESSURE OF THE CAPSULES TWO CONSTITUENT SPHERES
            double pressure_1 = Double.valueOf((String)capsule_part.getData("pressure"));
            double pressure_2 = Double.valueOf((String)other_capsule_part.getData("pressure"));
            double total_pressure = pressure_1 + pressure_2;

            int r = 10;
            int g = 10;
            int b = 10;
            int a = 255;

            r += (10 * total_pressure);
            r = r > 255 ? 255 : r;

            Color colour = new Color(r, g, b, a);

            capsule_part.addData("colour", colour);
            other_capsule_part.addData("colour", colour);*/
        }else
            capsule_parts.put(agent_id, capsule_part);
    }

    public void bufferCapsules(){
        HashMap<Long, CellEncoding> encoding = population_encoding.getCastedInstances();

        for(int i = 0; i < encoding.size(); i++){
            CellEncoding capsule_part = encoding.get(i);
            if(capsule_part == null)
                continue;
            storeCapsulePart(capsule_part);
        }
    }

    /** Resolve the colour of a given cell type (species) **/
    public Color resolveCellColour(String cell_type){
        if(cell_type.equals("weak_species")) return new Color(10, 10, 150, 255);
        if(cell_type.equals("am")) return new Color(150, 10, 10, 255);
        if(cell_type.equals("sg")) return new Color(10, 150, 10, 255);
        return Color.ORANGE;
    }

    /** Generate the GUI **/
    public void buildGUI(){
        ColourSchemeManager.loadDefault();
        ColourSchemeManager.loadScheme(mode.equals("figure") ? "light" : "dark");

        // create the GUI and make it visible
        gui = new GUIFrame();
        gui.setVisible(true);

        // add the bacteria drawer
        gui.addDrawer(new BoundaryDrawerStatic(world_min, world_max), true);
        //gui.addDrawer(new BacteriaDrawerStatic(), true);
        gui.addDrawer(new GeometryDrawerStatic(), true);
        //gui.addDrawer(new SliceDrawerStatic(), true);

        // position the GU
        GUIFrame.getCurrent().canvas.setCenter(Axis.X, -200);
        GUIFrame.getCurrent().canvas.setCenter(Axis.Y, 150);
        GUIFrame.getCurrent().canvas.setScale(0.50);
        GUIFrame.getCurrent().setSize(SimbioticsConfig.view_width, SimbioticsConfig.view_height);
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
