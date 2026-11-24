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

import simbiotics.core.objects.PhysicalForce;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.solvers.PhysicsSolver;
import simbiotics.core.engine.Constants;
import simbiotics.core.model.World;
import cx3dp.utilities.Matrix;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

import static cx3dp.utilities.Matrix.randomNoise;

/**
 * Created by jonny on 08/07/15.
 */
public class StandardPhysics extends PhysicsSolver {

    public boolean copy_this = false;
    public boolean copy_forces = false;

    public double time_step;
    public double one_over_timestep;
    public double time_step_squared;

    /** Constructors **/
    public StandardPhysics(PhysicalForce... forces){
        super("standard", forces);
        loadTimeStep();
        dimensions = 3;
    }
    public StandardPhysics(Geometry geometry, ArrayList<PhysicalForce> forces){
        super("standard", geometry, forces);
        loadTimeStep();
        dimensions = 3;
    }

    public void loadTimeStep(){
        time_step = Constants.get("TIME_STEP");
        one_over_timestep = 1 / time_step;
        time_step_squared = Math.pow(time_step, 2);
    }

    /** Install an instance of this physical system into a geometry **/
    @Override
    public PhysicsSolver installInto(Geometry geometry){
        loadTimeStep();
        if(copy_this)
            return new StandardPhysics(geometry, copy_forces ? copyForces() : forces);
        else
            return this;
    }

    public boolean runPhysics(Geometry geometry){
        geometry.prefetchDependencies();

        geometry.force[0] = 0;
        geometry.force[1] = 0;
        geometry.force[2] = 0;

        // run all of the forces and get the total force acting on this point mass
        geometry.future_force = Matrix.add(geometry.future_force, runForces(geometry));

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
