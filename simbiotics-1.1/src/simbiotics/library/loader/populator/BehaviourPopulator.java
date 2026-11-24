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

package simbiotics.library.loader.populator;

import simbiotics.utils.json.JSONPipe;
import simbiotics.core.engine.Library;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.core.model.ModelData;

import java.util.ArrayList;

/**
 * Created by jonny on 11/03/17.
 */
public class BehaviourPopulator extends Populator {
    @Override
    public void populate(String id, String type, ArrayList species_data){
        iBehaviour new_link = Library.getModule(type).getCopy();

        try{
            JSONPipe.loadJSONData(species_data, new_link);
        }catch(Exception e){
            e.printStackTrace();
        }
        new_link.setBehaviourId(id);
        ModelData.modules_map.put(id, new_link);
        ModelData.modules_id_map.put(id, type);
    }
}
