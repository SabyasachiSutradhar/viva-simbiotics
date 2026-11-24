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

package simbiotics.library.behaviour.eps._testing;

import cx3dp.utilities.Matrix;
import simbiotics.core.objects.Biomass;
import simbiotics.library.agents.EPSParticle;
import simbiotics.core.objects.Adherence;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.base.Behaviour;
import simbiotics.plugs.interfaces.iBehaviour;
import simbiotics.core.model.World;
import simbiotics.core.engine.Constants;
import simbiotics.utils.maths.Maths;

/**
 * Created by jonny on 09/07/15.
 */
public class PaperSecretingCapsule extends Behaviour {
    public double volume_previous, max_tries = 10;
    public int count = 0;
    public double growth_rate;
    public double deviation;
    public double volume_threshold;
    public int max_secretions = 100;
    public int secretions = 0;
    public double range_factor = 4.5;

    /** Conjugation Constructor(s) **/
    public PaperSecretingCapsule(){
        this.behaviour_type = "eps_capsule";
        this.volume_previous = 0;
        initialiseBiomass(0);
    }
    public PaperSecretingCapsule(double growth_rate, double deviation, double volume_threshold){
        this();
        this.volume_previous = 0;
        this.volume_threshold = volume_threshold;
        this.growth_rate = growth_rate;
        this.deviation = deviation;
        initialiseBiomass(0);
    }

    public PaperSecretingCapsule(double growth_rate, double deviation, double volume_threshold, double volume, double volume_previous){
        this();
        this.growth_rate = growth_rate;
        this.deviation = deviation;
        this.volume_threshold = volume_threshold;
        this.volume_previous = volume_previous;
        initialiseBiomass(volume);
    }

    /** Get a copy of this module **/
    public iBehaviour getCopy(){
        double volume = inert_biomass.getVolume();
        inert_biomass.setVolume(volume / 2);
        volume_previous /= 2;
        PaperSecretingCapsule new_capsule = new PaperSecretingCapsule(growth_rate, deviation, volume_threshold, volume, volume_previous);
        new_capsule.setActive(active);
        new_capsule.range_factor = range_factor;
        new_capsule.max_secretions = max_secretions;
        return new_capsule;
    }

    public void apply(){

    }


    /** Run the module at each iteration **/
    public void run(){

        double num_of_neighbours_within_10r = agent.getBody().getNeighboringPhysicalNodes(range_factor * agent.getRadiusOfActiveBiomass()).size();
        double current_growth_rate = growth_rate / ((Math.pow(2, num_of_neighbours_within_10r) * 0.01) + 0.99);

        count = 0;
        Geometry geometry = getAgent().getGeometry();
        //if(geometry.getPressure() > 3) return;

        // get the volume of the inert biomass
        final double volume = inert_biomass.getVolume();

        // if capsule large enough to secrete EPS particle
        if(volume > volume_threshold){

            // do not secrete if max secretions occurred
            if(count++ > max_tries)
                return;

            // initialise placement variables
            World world = World.getInstance();
            double distance = geometry.getRadius() + EPSParticle.getBirthRadius();
            double[] position = new double[]{0.0, 0.0, 0.0};
            boolean positionFound = false;

            // try to find a position to place the EPS particle
            while(!positionFound){
                positionFound = true;

                // generate a random position next to the cell
                position = Matrix.add(geometry.getMassLocation(), Matrix.scalarMult(distance, Maths.randomUnitVector()));
                position = world.positionIntoBounds(position);

                // if the position isn't valid, then exit
                if(!world.positionIsAvailable(position))
                    return;
            }

            if(secretions++ > max_secretions)
                return;

            // generate the EPS particle
            EPSParticle.generateStickyEPS(position, new Adherence(1.0));

            // shrink the capsule
          //  geometry.changeMassByAmount(-volume);
            inert_biomass.setVolume(0);
            volume_previous = 0;
            return;
        }

        // calculate the growth (change in volume) in relation to time
        double dV = current_growth_rate - deviation + (Math.random() * (2*deviation));
        dV *= Constants.get("TIME_STEP");

        // grow the inert biomass volume
        inert_biomass.changeVolume(dV);

        // set the new volume of the cell geometry
       // geometry.changeMassByAmount(dV);

        // store the previous volume
        volume_previous = inert_biomass.getVolume();
    }

    /** Getters and setters **/
    public double getVolume(){
        return inert_biomass.getVolume();
    }
    public void setGrowthRate(double growth_rate){ this.growth_rate = growth_rate; }


    /** Returns true if the module has inert biomass **/
    public boolean hasVolume(){
        return inert_biomass != null;
    }
/*
    // Get the inert biomass
    public Volume getInertBiomass(){
        return inert_biomass;
    }

    // Set the inert biomass
    public void setInertBiomass(Volume inert_biomass){
        this.inert_biomass = inert_biomass;
    }

    // Initialise the biomass
    public void initialiseBiomass(){
        inert_biomass = new Biomass();
    }
*/
    /** Intialise the biomass with a given volume **/
    public void initialiseBiomass(double volume){
        inert_biomass = new Biomass(volume);
    }
}
