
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

package simbiotics.library.models._ding;

import simbiotics.plugs.interfaces.iDecoder;
import simbiotics.visualisation.graphics.render.GUIFrame;
import simbiotics.plugs.interfaces.iGUIBuilder;
import simbiotics.visualisation.renderer.cellparsers.iProcessor;
import simbiotics.library.structures.Pair;
import simbiotics.utils.tools.model_encoding.CellEncoding;
import simbiotics.utils.tools.model_encoding.PopulationEncoding;
import simbiotics.plugs.interfaces.iEncoding;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 02/04/16.
 */
public class ImageRenderer {
    public static PopulationEncoding population_encoding;
    public GUIFrame gui;
    public double[] world_min;
    public double[] world_max;
    public HashMap<String, iProcessor> parsers;
    public ArrayList<iProcessor> modifiers;
    public String mode;
    public iDecoder decoder;
    public iGUIBuilder gui_builder;

    public static HashMap<Integer, CellEncoding> capsule_parts = new HashMap<>();
    public static HashMap<Integer, Pair<CellEncoding, CellEncoding>> capsules = new HashMap();

    public static ArrayList<Long> to_remove = new ArrayList<>();

    /** Load a given .csv file and visualise it **/
    public PopulationEncoding load(String file_name) throws IOException{
        try(BufferedReader reader = new BufferedReader(new FileReader(file_name))){
            population_encoding = decoder.decode(reader, this);
        }

        bufferCapsules();
        removeDuplicateSpheresInCapsules();
        return population_encoding;
    }


    public void removeDuplicateSpheresInCapsules(){
        for(Long geometry_id : to_remove)
            population_encoding.getInstances().remove(geometry_id);
    }


    public void buildGUI(){
        gui_builder.buildGUI(this);
    }

    public boolean filterCellData(iEncoding cell_data){
        return !parsers.containsKey("cell_parser") ? true : (boolean)parsers.get("cell_parser").parse(cell_data);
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

    public void bufferCapsules(){
        HashMap<Long, CellEncoding> encoding = population_encoding.getCastedInstances();

        for(Map.Entry<Long, CellEncoding> entry : encoding.entrySet()){
            CellEncoding capsule_part = entry.getValue();
            if(capsule_part == null)
                continue;
            storeCapsulePart(capsule_part);
        }
    }

    public void storeCapsulePart(CellEncoding capsule_part){
        int agent_id = Integer.valueOf((String) capsule_part.getData("agent_id"));
        CellEncoding other_capsule_part = capsule_parts.get(agent_id);
        if(other_capsule_part != null){
            capsules.put(agent_id, new Pair(capsule_part, other_capsule_part));
            Long id1 = null;
            id1 = Long.valueOf(String.valueOf(capsule_part.getData("geometry_id")));
            if(id1 == null)
                id1 = Long.valueOf(String.valueOf(capsule_part.getData("geometry id")));
            Long id2 = Long.valueOf(String.valueOf(other_capsule_part.getData("geometry_id")));
            if(id2 == null)
                id2 = Long.valueOf(String.valueOf(other_capsule_part.getData("geometry id")));

            to_remove.add(id1);
            to_remove.add(id2);
        }else{
            capsule_parts.put(agent_id, capsule_part);
        }
    }


}
