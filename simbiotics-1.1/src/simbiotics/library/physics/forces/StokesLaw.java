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
import cx3dp.utilities.Matrix;
import simbiotics.utils.json.JSONObject;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Created by jonny on 11/07/15.
 */
public class StokesLaw extends PhysicalForce {
    protected double dynamic_viscosity;

    /** Constructors **/
    public StokesLaw(){
        super("stokes_law");
        this.dynamic_viscosity = 0;
    }
    public StokesLaw(double dynamic_viscosity){
        super("stokes_law");
        this.dynamic_viscosity = dynamic_viscosity;
    }
    public StokesLaw(String id){
        super(id);
    }

    /** Get the force of friction **/
    public double[] getForce(Geometry geometry){
        //Geometry geometry = physical_system.getGeometry();
        return Matrix.scalarMult(-6 * Math.PI * dynamic_viscosity * geometry.getRadius(), geometry.getVelocity());
    }

    /** Get a copy of this friction component **/
    public StokesLaw getCopy(){
        return new StokesLaw(dynamic_viscosity);
    }

    /** Parse JSON parameter_map **/
    public void parseJSONParameters(JSONObject force_data){
        dynamic_viscosity = force_data.getInt("dynamic_viscosity");
    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        dynamic_viscosity = is.readDouble();
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException{
        os.writeDouble(dynamic_viscosity);
    }
}
