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

package simbiotics.library.exporters.sampler.samples;

import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Sample;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;

import java.util.Collection;

/**
 * Created by jonny on 26/01/17.
 */
public class GeometryNumber extends Sample {
    public String geometry_type = "";

    public GeometryNumber(){}
    public GeometryNumber(String species_id){
        this.geometry_type = species_id;
    }


    public double takeSample(){
        Collection<Geometry> geometries = World.getInstance().getGeometryList();

        double total = 0;
        for(Geometry geometry : geometries){
            if(!geometry.<iAgent>getAgentCasted().getAgentType().equals(geometry_type))
                continue;
            total ++;
        }

        return total;
    }

    public String getID(){
        return geometry_type;
    }
}