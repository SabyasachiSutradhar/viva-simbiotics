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

package simbiotics.plugs.interfaces;

import cx3dp.physics.Volumen;
import cx3dp.spacialOrganisation.SpaceNodeFacade;
import cx3dp.spacialOrganisation.SpatialOrganizationNode;
import cx3dp.utilities.HashT;
import simbiotics.library.chemistry.Chemical;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.core.objects.PhysicalNode;
import simbiotics.plugs.base.Agent;

import java.awt.*;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;

/**
 * Created by jonny on 25/02/17.
 */
public interface iBody extends Volumen {
    void uninstall();
    void installLocally();

    void apply();

    double[] getMassLocation();

    ArrayList<Geometry> getFullBody();
    ArrayList<Geometry> getFullStructure();

    void setColor(Color colour);
    Color getColor();

    void addIntracellularChemical(Chemical chemical);

    HashT<String, Chemical> getIntracellularChemicals();

    ArrayList<Geometry> getContactingGeometries();

    double getMass();
    void changeMassByAmount(double delta_mass);

    void setMass(double mass, boolean update_diameter);

    void setMass(double mass);

    double getVolume();
    void setBirthDiameter(double birth_diameter);
    double getBirthDiameter();
    void setDiameter(double diameter);
    void setDiameter(double diameter, boolean update_mass);

    double getDiameter();
    void changeDiameter(double diameter);
    double getRadius();

    void setPressure(double pressure);

    void addPressure(double pressure);

    double getPressure();

    void applyForce(double[] force);

    iBody divide(double ratio);

    SpatialOrganizationNode getSoNode();

    void setSoNode(SpaceNodeFacade son);

    void installGeometry(Geometry geometry, double[] position);
    void installGeometries(iBody new_body, double[] position);

    void addGeometry(Geometry geometry, double[] position);
    void setParentGeometry(Geometry geometry);
    void addParentGeometry(Geometry geometry, double[] position);
    Agent getAgent();

    void setAgent(Agent agent);

    double getExtracellularConcentration(String chemical_id);

    void modifyExtracellularQuantity(String id, double rate);
    void modifyIntracellularQuantity(String id, double rate);


    void setVelocity(double[] velocity);

    Geometry getParentGeometry();

    Collection<PhysicalNode> getNeighboringPhysicalNodes();

    ArrayList<PhysicalBond> getPhysicalBonds();

    void setDirection(double[] direction);

    Collection<PhysicalNode> getNeighboringPhysicalNodes(double v);

    double[] getVelocity();

    int[] getWrapped();

    double getSheppardConcentration(String chemical_id);

    HashMap<String, Chemical> getExtracellularChemicals();

    double getIntracellularConcentration(String chemical_id);

    Long getId();

    void addForceImmunity(String force_id);

    void setAdherence(double adherence);

    iBody getCopy();

    void addChildGeometry(Geometry child_geometry, double[] position, Geometry geometry);

    String getBodyType();

    double getDensity();

    double getSurfaceArea();

    void setIntracellularChemicalQuantity(String chemical_id, double quantity);

    void rotate(double[] rotation);
}
