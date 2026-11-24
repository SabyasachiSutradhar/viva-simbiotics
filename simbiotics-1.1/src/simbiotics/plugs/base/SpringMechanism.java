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

package simbiotics.plugs.base;


import simbiotics.plugs.interfaces.iInteractionMechanism;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.TypeBinding;
import simbiotics.core.engine.Constants;

/**
 * Created by jonny on 03/07/15.
 */
public class SpringMechanism implements iInteractionMechanism {

    @DomainBinding(target="interaction_mechanisms")
    public String mechanism_id = "spring_mechanism";

    @TypeBinding(type="interaction_mechanisms")
    public String mechanism_type = "spring_mechanism";
    public double spring_constant = 30;
    public double extension_percentage = 0.5;
    public double spring_offset = 0.1;
    public double rate = 100;

    /** Constructors **/
    public SpringMechanism(){}
    public SpringMechanism(double spring_constant){
        this(spring_constant, Constants.get("DEFAULT_INTERACTION_RATE"));
    }
    public SpringMechanism(double spring_constant, double rate){
        this(spring_constant, rate, Constants.get("SPRING_EXTENSION"));
    }
    public SpringMechanism(double spring_constant, double rate, double extension_percentage){
        this(spring_constant, rate, extension_percentage, Constants.get("SPRING_OFFSET"));
    }
    public SpringMechanism(double spring_constant, double rate, double extension_percentage, double spring_offset){
        this.spring_constant = spring_constant;
        this.rate = rate;
        this.extension_percentage = extension_percentage;
        this.spring_offset = spring_offset;
    }
    public iInteractionMechanism getCopy(){
        SpringMechanism spring = new SpringMechanism();
        spring.mechanism_id = mechanism_id;
        spring.mechanism_type = mechanism_type;
        spring.spring_offset = spring_offset;
        spring.spring_constant = spring_constant;
        spring.extension_percentage = extension_percentage;
        spring.rate = rate;
        return spring;
    }

    /** Getters and setters **/
    public double getSpringConstant() {
        return spring_constant;
    }
    public void setSpringConstant(double spring_constant) {
        this.spring_constant = spring_constant;
    }
    public double getExtensionPercentage() {
        return extension_percentage;
    }
    public void setExtensionPercentage(double extension_percentage) {
        this.extension_percentage = extension_percentage;
    }
    public double getSpringOffset() {
        return spring_offset;
    }
    public void setSpringOffset(double spring_offset){
        this.spring_offset = spring_offset;
    }
    public void setRate(double rate){
        this.rate = rate;
    }
    public double getRate(){
        return rate;
    }
    public String getMechanismType(){
        return mechanism_type;
    }
    public void setMechanismId(String mechanism_id){
        this.mechanism_id = mechanism_id;
    }
    public String getMechanismId(){
        return mechanism_id;
    }
}
