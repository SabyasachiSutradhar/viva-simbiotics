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

package simbiotics.library.physics.systems.collisions;

import simbiotics.plugs.base.Geometry;
import simbiotics.core.solvers.CollisionSolver;
import simbiotics.library.physics.systems.collisions.colliders.SphereSphereCollider;
import simbiotics.library.physics.systems.collisions.colliders.iCollider;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;

import static cx3dp.utilities.Matrix.*;

/**
 * Created by jonny on 11/07/15.
 */
public class ModularCollisions extends CollisionSolver {
    private static ModularCollisions instance = null;
    public HashMap<String, iCollider> colliders;

    public ModularCollisions(){
        super("standard");
        colliders = new HashMap<>();
        colliders.put("sphere_sphere".intern(), new SphereSphereCollider());
       // colliders.put("sphere_capsule".intern(), new SphereCapsuleCollider());
       // colliders.put("capsule_sphere".intern(), new SphereCapsuleCollider());
       // colliders.put("capsule_capsule".intern(), new CapsuleCapsuleCollider());
    }

    @Override
    public CollisionSolver installInto(Geometry geometry){
        return this;
    }

    /**
     * Get instance of the collider
     **/
    public static ModularCollisions getInstance(){
        if(instance == null)
            instance = new ModularCollisions();
        return instance;
    }

    /**
     * Returns ture if Geometry 'a' is in contact 'b'
     **/
    @Override
    public boolean isContacting(Geometry a, Geometry b){
        double[] force = getForceOn(a, b);
        if(norm(force) > 1E-15)
            return true;
        return false;
    }

    /**
     * Get the force acting on Geometry 'a' from 'b'
     **/
    @Override
    public double[] getForceOn(Geometry a, Geometry b){
        return colliders.get(a.getType().concat("_" + b.getType())).getForce(a, b);

    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void deserialize(DataInputStream is) throws IOException{

    }

    public void serialize(DataOutputStream os) throws IOException {

    }
}
