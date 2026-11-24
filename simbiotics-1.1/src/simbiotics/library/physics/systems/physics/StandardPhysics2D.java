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

package simbiotics.library.physics.systems.physics;

import cx3dp.utilities.Matrix;
import simbiotics.library.structures.Pair;
import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.solvers.PhysicsSolver;
import simbiotics.utils.orientation.Axis;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 08/07/15.
 */
public class StandardPhysics2D extends PhysicsSolver {

    public boolean copy_this = false;
    public boolean copy_forces = false;

    public double time_step;
    public double one_over_timestep;
    public double time_step_squared;

    /** Constructors **/
    public StandardPhysics2D(){
        super("standard_2d");
        this.plane = 0.0;
        axis = Axis.Y;
        time_step = Constants.get("TIME_STEP");
        one_over_timestep = 1 / time_step;
        time_step_squared = Math.pow(time_step, 2);
        dimensions = 2;
    }
    public StandardPhysics2D(Pair<Axis, Double> plane, PhysicalForce... forces){
        super("standard_2d", forces);
        this.plane = plane.getValue();
        axis = plane.getKey();
        time_step = Constants.get("TIME_STEP");
        one_over_timestep = 1 / time_step;
        time_step_squared = Math.pow(time_step, 2);
        dimensions = 2;
    }
    public StandardPhysics2D(Geometry geometry, ArrayList<PhysicalForce> forces){
        super("standard_2d", geometry, forces);
        time_step = Constants.get("TIME_STEP");
        one_over_timestep = 1 / time_step;
        time_step_squared = Math.pow(time_step, 2);
        dimensions = 2;
    }

    /** Install an instance of this physical system into a geometry **/
    @Override
    public PhysicsSolver installInto(Geometry geometry){
        if(copy_this)
            return new StandardPhysics2D(geometry, copy_forces ? copyForces() : forces);
        else
            return this;
    }

    public boolean runPhysics(Geometry geometry){
        geometry.prefetchDependencies();

        geometry.force[0] = 0;
        geometry.force[1] = 0;
        geometry.force[2] = 0;

        // run all of the forces and get the total force acting on this point mass
        geometry.force = Matrix.add(geometry.force, runForces(geometry));
        geometry.force[axis.ordinal()] = 0;

        geometry.mass_previous_location = geometry.mass_location;

        return true;
    }

    public double[] runForces(Geometry geometry){
        double[] total_force = {0.0, 0.0, 0.0};
        for(PhysicalForce force: forces)
            if(geometry.feelsForce(force.getID()))
                total_force = Matrix.add(total_force, force.getForce(geometry));
        return total_force;
    }

    public void verletIntegration(Geometry geometry){

        // evaluate the mass location
        geometry.mass_location = Matrix.add(
                geometry.mass_location,
                Matrix.scalarMult(
                        time_step,
                        geometry.mass_velocity
                )
        );

        geometry.mass_location = Matrix.add (
                geometry.mass_location,
                Matrix.scalarMultFast(
                        time_step_squared,
                        Matrix.scalarMult((1 / geometry.mass), geometry.force)
                )
        );

        // evaluate the mass velocity
        geometry.mass_velocity = Matrix.scalarMultFast(
                one_over_timestep,
                Matrix.subtract(
                        geometry.mass_location,
                        geometry.mass_previous_location
                )
        );


        geometry.mass_location[axis.ordinal()] = plane;

    }

    public void applyPhysicsCalculations(Geometry geometry){
        geometry.force = Matrix.add(geometry.force, geometry.future_force);
        geometry.pressure = geometry.new_pressure;
        geometry.future_force[0] = 0;
        geometry.future_force[1] = 0;
        geometry.future_force[2] = 0;
        geometry.new_pressure = 0;

        if(geometry.force != null)
            verletIntegration(geometry);

        // collide with world boundary
        World world = World.getInstance();
        world.collideWithBoundary(geometry);

        if(!World.getInstance().isInBounds(geometry.getTemporaryMassLocation()))
            return;

        if(!geometry.awake)
            return;

        geometry.updateSpatialOrganizationNodePosition();
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    public void deserialize(DataInputStream is) throws IOException{
        super.deserialize(is);
    }

    public void serialize(DataOutputStream os) throws IOException {
        super.serialize(os);
    }
}
