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

package simbiotics.library.behaviour.metabolism.reaction.kinetic_factors;

import simbiotics.plugs.interfaces.iKineticFactor;

/**
 * Created by jonny on 26/01/16.
 */
public class InhibitingKinetic implements iKineticFactor {

    // inhibiting substance and its half saturation concentration
    public String chemical_id = "";
    public double half_sat = 0;
    public String kinetic_type = "inhibition";

    /** Constructors and copy **/
    public InhibitingKinetic(){}
    public InhibitingKinetic(String chemical_id, double half_sat){
        this.chemical_id = chemical_id;
        this.half_sat = half_sat;
    }
    public InhibitingKinetic getCopy(){
        return new InhibitingKinetic(chemical_id, half_sat);
    }

    /** Inhibition dynamics **/
    public double value(double substance_concentration){
        return half_sat / (half_sat + substance_concentration);
    }
    public double diff(double substance_concentration){
        return -half_sat / Math.pow(half_sat + substance_concentration, 2);
    }

    /** Getters and setters **/
    public void setSubstanceId(String substance_id){
        this.chemical_id = substance_id;
    }
    public String getChemicalId(){
        return chemical_id;
    }
    public void setHalfSaturationValue(double half_sat){
        this.half_sat = half_sat;
    }
    public double getHalfSaturationValue(){
        return half_sat;
    }
}
