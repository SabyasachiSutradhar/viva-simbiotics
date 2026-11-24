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
import simbiotics.library.agents.Cell;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Created by jonny on 23/09/15.
 */
public class NonSpecific extends Behaviour {

    public double spring_constant;
    public double p_adhesion;
    public double range_factor;
    public double time_step;

    private ArrayList<Geometry> new_interactions;
    private ArrayList<Geometry> interactions;

    /** NonSpecific Constructor(s) and copy **/
    public NonSpecific(){
        this.behaviour_type = "non_specific";
        this.new_interactions = new ArrayList<>();
        this.time_step = Constants.get("TIME_STEP");
    }
    public NonSpecific(double p_adhesion, double range_factor, double spring_constant){
        this.behaviour_type = "non_specific";
        this.p_adhesion = p_adhesion;
        this.range_factor = range_factor;
        this.spring_constant = spring_constant;
        this.new_interactions = new ArrayList<>();
        this.time_step = Constants.get("TIME_STEP");
    }
    public iBehaviour getCopy() {
        NonSpecific non_specific = new NonSpecific();
        non_specific.p_adhesion = p_adhesion;
        non_specific.spring_constant = spring_constant;
        non_specific.range_factor = range_factor;
        non_specific.actino_actino_k = actino_actino_k;
        non_specific.actino_strep_k = actino_strep_k;
        non_specific.strep_strep_k = strep_strep_k;
        non_specific.inheritance_probability = inheritance_probability;
        non_specific.behaviour_id = behaviour_id;
        return non_specific;
    }

    /** Apply the module synchronously with all other modules **/
    public void apply(){
        if(interactions == null)
            interactions = new ArrayList<>();
        synchronized(new_interactions){
            for(Geometry geometry : new_interactions)
                interactions.add(geometry);
            new_interactions.clear();
        }

    }

    public double actino_actino_k;
    public double actino_strep_k;
    public double strep_strep_k;

    /** Run the module at each iteration **/
    public void run(){
        Geometry geometry = agent.getBody().getParentGeometry();
        interactions = new ArrayList<>();

        double range = range_factor * geometry.getRadius();

        for(PhysicalNode other : agent.getBody().getNeighboringPhysicalNodes(range)){

            if(!other.isGeometric())
                continue;

            // pair iterator - only check against cells with a greater id
            Geometry other_geometry = (Geometry)other;
            if(geometry.getId() > other_geometry.getId())
                continue;

            // skip if same cell (same agent id)
            if(geometry.getAgent().getID() == other_geometry.getAgent().getID())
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

            // if the distance between the cells is the sum or their radii plus some small margin, then don't interact (otherwise they force an overlap and collision forces are very high)
            if(distance <= (r1 + r2) * 1.01)
                continue;

            // get the direction which the force acts
            double[] dir = Matrix.normalize(line);


            //////////// TEMPORARY - THIS IS JUST FOR THE DENTAL CASE STUDY ////
            if(((Cell)geometry.getAgent()).getAgentType().equals("actino")){
                if(((Cell)other_geometry.getAgent()).getAgentType().equals("actino")){
                    spring_constant = actino_actino_k;
                }
            }
            if(((Cell)geometry.getAgent()).getAgentType().equals("actino")){
                if(((Cell)other_geometry.getAgent()).getAgentType().equals("strep")){
                    spring_constant = actino_strep_k;
                }
            }
            if(((Cell)geometry.getAgent()).getAgentType().equals("strep")){
                if(((Cell)other_geometry.getAgent()).getAgentType().equals("actino")){
                    spring_constant = actino_strep_k;
                }
            }
            if(((Cell)geometry.getAgent()).getAgentType().equals("strep")){
                if(((Cell)other_geometry.getAgent()).getAgentType().equals("strep")){
                    spring_constant = strep_strep_k;
                }
            }
            ////////////////////////////////////////////////////

            // calculate the critical force (k/max_range^2)
            double force_crit = spring_constant / (range * range);

            // calculate the magnitude of the force of interaction (k/distance^2 - k/max_range^2)
            double force = spring_constant / (distance * distance);
            force -= force_crit;

            // calculate the force vector based on the magnitude and the direction
            double[] total_force = Matrix.scalarMult(force, dir);
            double normOfTheForce = Matrix.norm(total_force);
            if(normOfTheForce < Math.min(r1, r2) * Constants.get("TIME_STEP"))
                total_force = Matrix.scalarMult(Math.min(r1, r2) * Constants.get("TIME_STEP"), Matrix.normalize(total_force));

            // apply the force to the two cells
            geometry.applyForce(Maths.negativeMatrix(total_force));
            other_geometry.applyForce(total_force);

            // store the interaction partner
            synchronized(new_interactions){
                new_interactions.add(other_geometry);
            }

            try{
                if(other_geometry.getAgent().getType().equals("cell"))
                    ((iAgent) other_geometry.getAgent()).<NonSpecific> getCellModuleByKeyCasted("non_specific").addInteraction(geometry);
            }catch(Exception e){
                e.printStackTrace();
            }
        }
    }


    public void setPAdhesion(double p_adhesion){
        this.p_adhesion = p_adhesion;
    }
    public double getPAdhesion(){
        return p_adhesion;
    }
    public void addInteraction(Geometry geometry){
        new_interactions.add(geometry);
    }
    public ArrayList<Geometry> getInteractions(){
        return interactions;
    }


    ////////////////////////////////////////////////////////////////////////
    ////////////////	    Serialization         		////////////////////
    ////////////////////////////////////////////////////////////////////////

    @Override
    public void deserialize(DataInputStream is) throws IOException {
        super.deserialize(is);
        spring_constant = is.readDouble();
        p_adhesion = is.readDouble();
        range_factor = is.readDouble();
        new_interactions = new ArrayList<>();

    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        super.serialize(os);
        os.writeDouble(spring_constant);
        os.writeDouble(p_adhesion);
        os.writeDouble(range_factor);
    }
}
