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
public class Kinetic implements iKineticFactor {

    // growth substance
    public String chemical_id = "";
    public String kinetic_type = "basic";

    /** Constructors and copy **/
    public Kinetic(){}
    public Kinetic(String chemical_id){
        this.chemical_id = chemical_id;
    }
    public iKineticFactor getCopy(){
        return new Kinetic(chemical_id);
    }

    /** Growth constnats **/
    public double value(double substance_concentration){
        return 1.0;
    }
    public double diff(double substance_concentration){
        return 0.0;
    }

    /** Get and set **/
    public void setSubstanceId(String substance_id){
        this.chemical_id = substance_id;
    }
    public String getChemicalId(){
        return chemical_id;
    }
}
