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

package simbiotics.library.physics.forces;

import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.PhysicalBond;
import cx3dp.utilities.Matrix;
import simbiotics.utils.json.JSONObject;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static cx3dp.utilities.Matrix.subtract;

/**
 * Created by jonny on 12/07/15.
 */
public class Interactions extends PhysicalForce {

    /** Constructors **/
    public Interactions(){
        super("interactions_force");
    }
    public Interactions(String id){
        super(id);
    }

    /** Get the force of gravity **/
    public double[] getForce(Geometry geometry){
        double[] force_from_bonds = {0, 0, 0};

        /* for each bond */
        synchronized(geometry.physical_bonds){
            for(int i = 0; i < geometry.physical_bonds.size(); i++){
                PhysicalBond bond = geometry.physical_bonds.get(i);
                if(bond == null)
                    continue;
                bond.run();
                force_from_bonds = Matrix.add(force_from_bonds, bond.getForceOn(geometry));
            }
        }
        return force_from_bonds;
    }
    /** Get a copy of this gravity component **/
    public Interactions getCopy(){
        return new Interactions();
    }

    @Override
    public void parseJSONParameters(JSONObject force_data) {

    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{
    }
}
