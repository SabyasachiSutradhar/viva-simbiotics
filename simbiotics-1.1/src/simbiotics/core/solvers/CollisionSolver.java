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

package simbiotics.core.solvers;

import simbiotics.plugs.base.Geometry;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;

/**
 * Created by jonny on 11/07/15.
 */
abstract public class CollisionSolver implements Serializable {

    protected String id;

    public CollisionSolver(String id){
        this.id = id;
    }

    abstract public CollisionSolver installInto(Geometry geometry);
    abstract public double[] getForceOn(Geometry geometry, Geometry geometry1);
    abstract public boolean isContacting(Geometry geometry, Geometry geometry1);


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////
    public abstract void deserialize(DataInputStream is) throws IOException;
    public abstract void serialize(DataOutputStream os) throws IOException;

    public String getID(){
        return id;
    }
}
