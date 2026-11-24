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

package simbiotics.library.behaviour.aggregation;

import cx3dp.utilities.Matrix;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;
import simbiotics.utils.tools.Cloner;

/**
 * Created by jonny on 23/09/15.
 */
public class HertzianTheory extends Behaviour {

    // probably of an adhesion event
    public double spring_constant = 40;
    public double p_adhesion = 1.0;
    public double range_factor = 4;
    private double time_step;

    /** NonSpecific Constructor(s) and copy **/
    public HertzianTheory(){
        super("hertzian");

    }
    public HertzianTheory(double p_adhesion, double range_factor, double spring_constant){
        this();
        this.p_adhesion = p_adhesion;
        this.range_factor = range_factor;
        this.spring_constant = spring_constant;
        this.time_step = Constants.get("TIME_STEP");
    }

    @Override
    public void apply(){

    }

    public iBehaviour getCopy() {
        HertzianTheory hertzian =  new HertzianTheory(p_adhesion, range_factor, spring_constant);
        return Cloner.cloneBehaviour(hertzian, this);
    }


    /** Run the module at each iteration **/
    public void run(){
        Geometry geometry = agent.getGeometry();

        for(PhysicalNode other : agent.getBody().getNeighboringPhysicalNodes(range_factor)){

            if(!other.isGeometric())
                continue;

            // pair iterator - only check against cells with a greater id
            Geometry other_geometry = (Geometry)other;
            if(geometry.getId() > other_geometry.getId())
                continue;

            // 'roll dice' on adhesion event occurring
            if(Math.random() > p_adhesion * time_step)
                continue;

            // get the line and the distance between the two cell's center points
            double[] line = World.getInstance().getShortestVectorBetween(geometry, other_geometry);
            double distance = Matrix.norm(line);

            // get the cell's radii
            double r1 = geometry.getRadius();
            double r2 = other_geometry.getRadius();

            // if the distance between the cells is the sum or their radii plus some margin, then don't interact (otherwise they force an overlap and collision forces are very high)
            double overlap = (r1 + r2) - distance;
            if(overlap <= 0)
                continue;

            // get the direction which the force acts
            double[] dir = Matrix.normalize(line);

            // calculate the interaction constant based on the adherence values of the two cells
            double E = -50;
            double force = E * Math.pow(r1 + r2, 1/2) * Math.pow(overlap, 3/2);

            // calculate the force vector based on the magnitude and the direction
            double[] total_force = Matrix.scalarMult(force, dir);
            double normOfTheForce = Matrix.norm(total_force);
            if(normOfTheForce < Math.min(r1, r2) * time_step)
                total_force = Matrix.scalarMult(Math.min(r1, r2) * time_step, Matrix.normalize(total_force));

            // apply the force to the two cells
            geometry.applyForce(Maths.negativeMatrix(total_force), true);
            other_geometry.applyForce(total_force, true);
        }
    }

}
