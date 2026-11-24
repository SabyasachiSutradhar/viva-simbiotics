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

package simbiotics.library.loader.parsers;

import com.owlike.genson.Genson;
import com.owlike.genson.GensonBuilder;
import simbiotics.core.engine.Library;
import simbiotics.plugs.interfaces.iPopulator;
import simbiotics.library.loader.populator.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

/**
 * Created by jonny on 03/11/15.
 */
public class JSONModelParser {

    public static HashMap<String, iPopulator> populators = new HashMap();

    /**
     * Parse a .simbiotics.utils.json model file into model data
     **/
    public static void parseModel(String file_name){

        /* Print current working directory */
        Path currentRelativePath = Paths.get("");
        String s = currentRelativePath.toAbsolutePath().toString();
        System.out.println("ModelParser: Current dir: " + s);
        
        /* Create the JSON file object by reading in a .simbiotics.utils.json file */
        System.out.println("ModelParser: Loading: " + file_name);
        System.out.println("\n======================================\n");

        File json_file = new File(file_name);
        InputStream input_stream = null;
        try{
            input_stream = new FileInputStream(json_file);
        }catch(FileNotFoundException e){
            e.printStackTrace();
        }
        Genson genson = new GensonBuilder().create();
        JSONBuffer buffer = genson.deserialize(input_stream, JSONBuffer.class);
        ArrayList all_data = (ArrayList) buffer.data;
        parseAllData(all_data);
    }

    public static void parseAllData(ArrayList all_data){
        loadConstants(all_data);
        for(Object a_data : all_data)
            parseData(a_data);
    }

    public static void loadConstants(ArrayList all_data){
        for(Object a_data : all_data){
            if(a_data instanceof HashMap){
                HashMap<String, Object> map = (HashMap) a_data;

                String id = (String) map.get("id");
                if(id == null)
                    continue;
                if(!id.equals("constants"))
                    continue;

                Object data = map.get("data");

                iPopulator populator = new ConstantsPopulator();
                populator.load(id, data, "", "");
                return;
            }
        }

        System.out.println("JSONModelParser() : Failed to load constants from the json model.");
    }

    public static void parseData(Object data){
        String key;
        Object value;

        if(data instanceof Map.Entry){
            Map.Entry entry = (Map.Entry)data;
            key = String.valueOf(entry.getKey());
            value = entry.getValue();
            processData(value);
            return;
        }

        if(data instanceof String){
            String[] tokens = ((String) data).split("=");

            if(tokens != null){
                key = tokens[0];
                value = tokens[1];
                processData(value);
                return;
            }
        }
        processData(data);
    }

    public static void processData(Object data){
        if(data instanceof Collection){
            ArrayList data_array = (ArrayList)data;
            for(Object inner : data_array)
                parseData(inner);
        }
        if(data instanceof HashMap){
            HashMap data_array = (HashMap)data;
            if(!parseMap(data))
                for(Object inner : data_array.entrySet())
                    parseData(inner);
        }
    }

    public static boolean parseMap(Object map_obj){
        if(!(map_obj instanceof HashMap))
            return false;

        HashMap<String, Object> map = (HashMap)map_obj;

        String id = (String)map.get("id");
        Object data = map.get("data");

        iPopulator populator = populators.get(id);
        if(populator == null)
            return false;

        populator.load(id, data, Library.getID(id), Library.getType(id));


        return true;

    }

    /**
     * Read in a .simbiotics.utils.json file to a string
     **/
    public static String readInJSON(String file_name){
        String text = "";

        try{
            text = new String(Files.readAllBytes(Paths.get(file_name)), StandardCharsets.UTF_8);
        }catch(IOException e){
            e.printStackTrace();
        }

        return text;
    }

    public static void loadDefault(){
        populators.put("world", new WorldPopulator());
        populators.put("systems", new SystemPopulator());
        populators.put("boundaries", new BoundaryPopulator());
        populators.put("forces", new ForcePopulator());
        populators.put("chemicals", new ChemicalPopulator());
        populators.put("initial_conditions", new InitialConditionPopulator());
        populators.put("surface_properties", new SurfacePropetyPopulator());
        populators.put("interactions", new InteractionsPopulator());
        populators.put("interaction_mechanisms", new InteractionMechanismPopulator());
        populators.put("states", new StatesPopulator());
        populators.put("conditions", new ConditionsPopulator());
        populators.put("actions", new ActionsPopulator());
        populators.put("transitions", new TransitionPopulator());
        populators.put("networks", new NetworkPopulator());
        populators.put("links", new LinksPopulator());
        populators.put("morphologies", new MorphologyPopulator());
        populators.put("behaviours", new BehaviourPopulator());
        populators.put("species", new SpeciesPopulator());
        populators.put("devices", new DevicePopulator());
        populators.put("exporters", new ExporterPopulator());
        populators.put("schedules", new SchedulePopulator());
        populators.put("drawers", new DrawersPopulator());
    }
}
