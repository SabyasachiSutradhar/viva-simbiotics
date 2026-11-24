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

package simbiotics.library.interactions;

import simbiotics.core.objects.BindingSite;
import simbiotics.plugs.base.SpringMechanism;
import simbiotics.plugs.interfaces.iInteraction;
import cx3dp.utilities.serialisation.CustomSerializable;
import simbiotics.core.model.World;
import simbiotics.utils.annotations.DomainBinding;
import simbiotics.utils.annotations.TypeBinding;
import simbiotics.utils.resolvers.MechanismResolver;
import simbiotics.library.structures.Pair;
import simbiotics.plugs.interfaces.iInteractionMechanism;
import simbiotics.plugs.interfaces.iHaveMechanism;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.Serializable;

/**
 * Created by jonny on 03/07/15.
 */
public class SpecificInteraction implements iInteraction, iHaveMechanism, Serializable, CustomSerializable {


    @DomainBinding(target="interactions")
    public String interaction_id = "specific_interaction";

    @TypeBinding(type="interactions")
    public String interaction_type = "specific_interaction";

    @DomainBinding(target="sites")
    public String partner_a = "";

    @DomainBinding(target="sites")
    public String partner_b = "";

    @DomainBinding(target="interaction_mechanisms")
    public String mechanism_id = "";

    private iInteractionMechanism mechanism;


    @Override
    public void setInteractionId(String interaction_id){
        this.interaction_id = interaction_id;
    }
    public String getInteractionId(){
        return interaction_id;
    }
    public void setInteractionType(String interaction_type){
        this.interaction_type = interaction_type;
    }
    public String getInteractionType(){
        return interaction_type;
    }

    @Override
    public void resolveMechanism(){
        if(mechanism_id.equals(""))
            return;
        mechanism = World.getInstance().getInteractionMechanismMap().get(mechanism_id).getCopy();
    }

    /** AbstractionInteraction constructor(s) **/
    public SpecificInteraction(){
        MechanismResolver.add(this);
    }
    public SpecificInteraction(SpringMechanism mechanism){
        this();
        this.mechanism = mechanism;
    }
    public SpecificInteraction(String interaction_id, String partner_a, String partner_b){
        this(interaction_id, partner_a, partner_b, null);
    }
    public SpecificInteraction(String interaction_id, Pair pair, iInteractionMechanism mechanism){
        this(interaction_id, String.valueOf(pair.getKey()), String.valueOf(pair.getValue()), mechanism);
    }
    public SpecificInteraction(String interaction_id, Pair pair, String mechanism_id){
        this(interaction_id, String.valueOf(pair.getKey()), String.valueOf(pair.getValue()), World.getInstance().getInteractionMechanismMap().get(mechanism_id).getCopy());
    }
    public SpecificInteraction(String interaction_id, String partner_a, String partner_b, iInteractionMechanism mechanism){
        this();
        this.interaction_id = interaction_id;
        this.partner_a = partner_a;
        this.partner_b = partner_b;
        this.mechanism = mechanism;
        if(mechanism != null)
            this.mechanism_id = mechanism.getMechanismId();
    }
    public iInteraction getCopy(){
        return new SpecificInteraction(interaction_id, partner_a, partner_b, mechanism == null ? null : mechanism.getCopy());
    }

    /** Returns true if the interaction consists of the two partners **/
    public boolean consistsOf(BindingSite a, BindingSite b){
        return partner_a.equals(a.getSiteId()) && partner_b.equals(b.getSiteId()) || partner_a.equals(b.getSiteId()) && partner_b.equals(a.getSiteId());
    }

    /** Returns true if the interaction consists of the two partners **/
    public boolean consistsOf(BindingSite a, String b){
        return partner_a.equals(a.getSiteId()) && partner_b.equals(b) || partner_a.equals(b) && partner_b.equals(a.getSiteId());
    }

    /** Get partner A **/
    public String getA() {
        return partner_a;
    }

    /** Set partner A **/
    public void setA(String a) {
        partner_a = a;
    }

    /** Get partner B **/
    public String getB() {
        return partner_b;
    }

    /** Set partner B **/
    public void setB(String b) {
        partner_b = b;
    }

    /** Get the id **/
    public String getID() {
        return interaction_id;
    }

    /** Set the id **/
    public void setID(String id) {
        this.interaction_id = id;
    }

    /** Set the bond template **/
    public void setBondTemplate(SpringMechanism bond){
        this.mechanism = bond;
    }

    /** Get the bond template **/
    public iInteractionMechanism getInteractionMechanism(){
        return mechanism;
    }

    @Override
    public void deserialize(DataInputStream is) throws IOException{
        interaction_id = is.readUTF();
        partner_a = is.readUTF();
        partner_b = is.readUTF();
        mechanism = new SpringMechanism(is.readDouble());
    }

    @Override
    public void serialize(DataOutputStream os) throws IOException {
        os.writeUTF(interaction_id);
        os.writeUTF(partner_a);
        os.writeUTF(partner_b);
        os.writeDouble(mechanism.getSpringConstant());
    }


}
