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

package simbiotics.loader;

import simbiotics.utils.maths.Maths;
import simbiotics.library.structures.Pair;
import simbiotics.utils.tools.model_encoding.CellEncoding;
import simbiotics.utils.tools.model_encoding.PopulationEncoding;
import simbiotics.plugs.interfaces.iEncoding;
import simbiotics.utils.tools.token_processor.GeometryTokensToCell;
import simbiotics.utils.tools.token_processor.iTokenProcessor;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 02/05/17.
 */
public class CellLoader {

    public static HashMap<Integer, iEncoding> capsule_parts = new HashMap<>();
    public static HashMap<Integer, Pair<iEncoding, iEncoding>> capsules = new HashMap();
    public static PopulationEncoding population_encoding;
    public static iTokenProcessor token_processor = new GeometryTokensToCell();

    /** Decode a geometry image file - turn it into a population encoding **/
    public static PopulationEncoding generatePopulation(String geometry_image_file){
        return generatePopulation(geometry_image_file, false);
    }
    public static PopulationEncoding generatePopulation(String geometry_image_file, boolean rods){
        population_encoding = new PopulationEncoding();
        String line = "";


        try(BufferedReader reader = new BufferedReader(new FileReader(geometry_image_file))){

            for(int i = 0; i <= 6; i++)
                line = reader.readLine();

            while(line != null){
                String[] tokens = line.split(",");
                iEncoding instance = token_processor.parse(tokens);
                population_encoding.addInstance(instance);

                line = reader.readLine();
            }
        }catch(Exception e){
            e.printStackTrace();
        }

        if(rods)
            return bufferEncoding();
        else
            return population_encoding;
    }

    public static iEncoding storeCapsulePart(iEncoding capsule_part){
        int agent_id = capsule_part.getData("agent_id");
        iEncoding other_capsule_part = capsule_parts.get(agent_id);
        if(other_capsule_part != null){
            iEncoding buffered_encoding = new CellEncoding();
            buffered_encoding.setData(capsule_part);
            buffered_encoding.addData("a", capsule_part);
            buffered_encoding.addData("b", other_capsule_part);
            buffered_encoding.addData("length", Maths.distanceBetween((double[])capsule_part.getData("position"), (double[])other_capsule_part.getData("position")));
            buffered_encoding.addData("position", Maths.centerBetween((double[])capsule_part.getData("position"), (double[])other_capsule_part.getData("position")));
            if(capsule_part.getData("pressure") != null)
                buffered_encoding.addData("pressure", (double)capsule_part.getData("pressure") + (double)other_capsule_part.getData("pressure"));
            return buffered_encoding;
        }
        else
            capsule_parts.put(agent_id, capsule_part);
        return null;
    }

    public static PopulationEncoding bufferEncoding(){
        HashMap<Long, CellEncoding> encoding = population_encoding.getCastedInstances();
        PopulationEncoding population_encoding_buffered = new PopulationEncoding();

        for(Map.Entry<Long, CellEncoding> entry : encoding.entrySet()){
            CellEncoding capsule_part = entry.getValue();
            if(capsule_part == null)
                continue;
            iEncoding buffered_encoding = storeCapsulePart(capsule_part);
            if(buffered_encoding == null)
                continue;
            population_encoding_buffered.addInstance(buffered_encoding);
        }
        return population_encoding_buffered;
    }
}
