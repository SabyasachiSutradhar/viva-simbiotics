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

package simbiotics.library.structures;

/**
 * Created by jonny on 04/12/16.
 */
public class ChemicalFlux {
    public String chemical_id = "";
    public double rate = 0;

    public ChemicalFlux(){

    }
    public ChemicalFlux(String chemical_id, double rate){
        this.chemical_id = chemical_id;
        this.rate = rate;
    }

    public String getSpeciesId(){
        return chemical_id;
    }
    public void setSpeciesId(String substance_id){
        this.chemical_id = substance_id;
    }
    public double getRate(){
        return rate;
    }
    public void setRate(double rate){
        this.rate = rate;
    }

    public ChemicalFlux getCopy(){
        return new ChemicalFlux(chemical_id, rate);
    }
}
