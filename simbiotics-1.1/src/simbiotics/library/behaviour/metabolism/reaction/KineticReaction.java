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

package simbiotics.library.behaviour.metabolism.reaction;

import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iKineticFactor;
import simbiotics.plugs.interfaces.iReaction;

import java.util.ArrayList;

/**
 * Created by jonny on 26/01/16.
 */
public class KineticReaction implements iReaction {
    public String reaction_id = "";
    public String catalyst_id = "";
    public boolean active = true;
    public boolean autocatalytic = false;
    public double max_rate = 0;
    public double yield = 0;
    private double catalyst_yield;
    public ArrayList<iKineticFactor> kinetic_factors = new ArrayList<>();


    /////////////// SORT THIS STUFF OUT


    public ChemicalSamplingMode mode = ChemicalSamplingMode.EXTRACELLULAR;



    ///////////////////////////////////////

    /** Constructos and copy **/
    public KineticReaction(){
        this.kinetic_factors = new ArrayList<>();
        this.active = true;
    }
    public KineticReaction(String reaction_id){
        this.reaction_id = reaction_id;
        this.kinetic_factors = new ArrayList<>();
        this.active = true;
    }
    public KineticReaction(String reaction_id, iKineticFactor... kinetic_factors){
        this.reaction_id = reaction_id;
        this.kinetic_factors = new ArrayList<>();
        this.active = true;
        for(iKineticFactor kinetic_factor : kinetic_factors)
            this.kinetic_factors.add(kinetic_factor);
    }
    public KineticReaction getCopy(){
        KineticReaction new_reaction = new KineticReaction();
        new_reaction.catalyst_id = catalyst_id;
        new_reaction.reaction_id = reaction_id;
        new_reaction.active = active;
        new_reaction.max_rate = max_rate;
        new_reaction.autocatalytic = autocatalytic;
        new_reaction.yield = yield;
        new_reaction.mode = mode;
        for(iKineticFactor kinetic_factor : kinetic_factors)
            new_reaction.addKineticFactor(kinetic_factor.getCopy());
        return new_reaction;
    }

    public double getConcentration(iAgent cell, iKineticFactor kinetic_factor){
        switch(mode){
            case EXTRACELLULAR:
                return cell.getBody().getExtracellularConcentration(kinetic_factor.getChemicalId());
            case INTRACELLULAR:
                return cell.getBody().getIntracellularConcentration(kinetic_factor.getChemicalId());
            case STATE:
                return (double) cell.getState(kinetic_factor.getChemicalId()).getValue();
        }

        return cell.getBody().getExtracellularConcentration(kinetic_factor.getChemicalId());
    }

    public void consumeSource(iAgent cell, iKineticFactor kinetic_factor, double marginal){
        switch(mode){
            case EXTRACELLULAR:
                cell.getBody().modifyExtracellularQuantity(kinetic_factor.getChemicalId(), -marginal);
                break;
            case INTRACELLULAR:
                cell.getBody().modifyIntracellularQuantity(kinetic_factor.getChemicalId(), -marginal);
                break;
            case STATE:
                cell.getState(kinetic_factor.getChemicalId()).addData(-marginal);
                break;
        }
    }

    /** Kinetic expression - calculate the growth rate for a given cell **/
    public double calculateGrowthRate(iAgent cell){

        double growth_rate;

        double[] marginal = new double[kinetic_factors.size()];
        double[] marginal_diff = new double[kinetic_factors.size()];

        int n = 0;
        for(iKineticFactor kinetic_factor : kinetic_factors){
            double concentration = getConcentration(cell, kinetic_factor);
            marginal[n] = kinetic_factor.value(concentration);
            marginal_diff[n++] = max_rate * kinetic_factor.diff(concentration);
            consumeSource(cell, kinetic_factor, 0.07);
        }
        growth_rate = max_rate;

        for(int i = 0; i < kinetic_factors.size(); i++){
            growth_rate *= marginal[i];
            for(int j = 0; j < kinetic_factors.size(); j++)
                if(i != j)
                    marginal_diff[j] *= marginal[i];
        }

        return growth_rate;
    }

    /** Kinetic factors **/
    public void addKineticFactor(iKineticFactor kinetic_factor){
        kinetic_factors.add(kinetic_factor);
    }
    public void addKineticFactors(ArrayList<iKineticFactor> kinetic_factors){
        for(iKineticFactor kinetic_factor : kinetic_factors)
            this.kinetic_factors.add(kinetic_factor);
    }
    public ArrayList<iKineticFactor> getKineticFactors(){
        return kinetic_factors;
    }
    public void setKineticFactors(ArrayList<iKineticFactor> kinetic_factors){
        this.kinetic_factors = kinetic_factors;
    }

    /** Getters and setters **/
    public boolean isAutocatalytic(){
        return autocatalytic;
    }
    public void setYield(double yield){
        this.yield = yield;
    }
    public double getYield(){
        return yield;
    }
    public double getMaxRate(){
        return max_rate;
    }
    public void setMaxRate(double max_rate) {
        this.max_rate = max_rate;
    }
    public void setAutocatalytic(boolean autocatalytic) {
        this.autocatalytic = autocatalytic;
    }
    public String getCatalyst(){
        return catalyst_id;
    }
    public void setCatalyst(String catalyst_id){
        this.catalyst_id = catalyst_id;
    }
    public boolean isActive(){
        return active;
    }
    public void setActive(boolean active){
        this.active = active;
    }
    public String getId(){
        return reaction_id;
    }

    public double getCatalystYield(){
        return catalyst_yield;
    }
}
