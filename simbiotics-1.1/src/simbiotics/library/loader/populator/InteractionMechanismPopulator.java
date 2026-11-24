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
import simbiotics.core.model.ModelData;
import simbiotics.plugs.interfaces.iInteractionMechanism;

import java.util.ArrayList;

/**
 * Created by jonny on 11/03/17.
 */
public class InteractionMechanismPopulator extends Populator {

    public void populate(String id, String type, ArrayList species_data){
        iInteractionMechanism new_exporter = Library.getInteractionMechanism(type).getCopy();

        try{
            JSONPipe.loadJSONData(species_data, new_exporter);
        }catch(Exception e){
            e.printStackTrace();
        }
        new_exporter.setMechanismId(id);
        ModelData.interaction_mechanisms.put(id, new_exporter);
    }
}
