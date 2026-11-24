package simbiotics.library.models.dna_hydrogel.util;

import cx3dp.parallelization.ObjectHandler.ThreadHandler;
import simbiotics.core.objects.PhysicalBond;
import simbiotics.plugs.base.Geometry;
import simbiotics.plugs.interfaces.iAgent;
import simbiotics.plugs.interfaces.iExporter;
import simbiotics.core.model.World;
import simbiotics.plugs.interfaces.iEncoder;
import simbiotics.library.behaviour.general.CellularProperties;
import simbiotics.utils.maths.Maths;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Created by jonny on 19/06/17.
 */
public class DNAConnectivityEncoder implements iEncoder {

    boolean no_repeats = true;

    public HashMap<double[], double[]> connections;

    public void encode(iExporter exporter){

        // write the headers
        exporter.print("x1");
        exporter.print("y1");
        exporter.print("z1");
        exporter.print("x2");
        exporter.print("y2");
        exporter.println("z2");

        // pause the simulation for scanning the state
        ThreadHandler.setPause(true);

        // loop through all of the cellular agents in the simulation world domain
        for(iAgent cell: World.getInstance().getCellList()){

            // get geometry and bonds associated with this cell
            Geometry geometry = cell.getGeometry();
            ArrayList<PhysicalBond> bonds = geometry.getPhysicalBonds();

            // loop through all of the cells bonds
            for(PhysicalBond bond : bonds){

                // if this is not a cell-cell bond (its an internal branch bond) then don't consider it
                if(!bond.getBondType().equals("cell_cell"))
                    continue;

                // get the cellular agent which it is connected to
                iAgent other_cell = (iAgent)bond.getOppositeGeometry(geometry).getAgent();

                // get the center positions of the two connected branches
                CellularProperties property_holder = cell.getCellModuleCasted("property_holder");
                CellularProperties other_property_holder = other_cell.getCellModuleCasted("property_holder");
                double[] position = ((Geometry)property_holder.getProperty("branch_id")).getAgent().getPosition();
                double[] other_position = ((Geometry)other_property_holder.getProperty("branch_id")).getAgent().getPosition();

                if(no_repeats)
                    if(isRepeated(position, other_position))
                        continue;

                // write the center positions of the two connected branches to the exporter
                exporter.print(String.valueOf(position[0]));
                exporter.print(String.valueOf(position[1]));
                exporter.print(String.valueOf(position[2]));
                exporter.print(String.valueOf(other_position[0]));
                exporter.print(String.valueOf(other_position[1]));
                exporter.println(String.valueOf(other_position[2]));
            }
        }

        // unpause the simulation
        ThreadHandler.setPause(false);
    }

    public boolean isRepeated(double[] position, double[] other_position){
        if(connections == null){
            connections = new HashMap<>();
            return true;
        }

        for(Map.Entry<double[], double[]> existing_connection : connections.entrySet()){
            double[] existing_position_1 = existing_connection.getKey();
            double[] existing_position_2 = existing_connection.getValue();

            if(Maths.areEquivalent(existing_position_1, position) && Maths.areEquivalent(existing_position_2, other_position))
                return true;

            if(Maths.areEquivalent(existing_position_2, position) && Maths.areEquivalent(existing_position_1, other_position))
                return true;
        }
        connections.put(position, other_position);
        return false;
    }
}
