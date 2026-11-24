package simbiotics.library.devices.chemicals.grid_samples;

import cx3dp.physics.diffusion.AbstractDiffusionNode;
import cx3dp.physics.diffusion.DiffusionNodeManager;
import simbiotics.plugs.interfaces.iAgent;

import java.util.ArrayList;

/**
 * Created by jonny on 02/09/17.
 */
public class xGridPressure extends xGridCellSample {
    public String chemical_id;

    public xGridPressure(){
    }

    public xGridPressure(String chemical_id){
        this.chemical_id = chemical_id;
    }

    public xGridPressure getCopy(){
        return new xGridPressure(chemical_id);
    }

    public double execute(double[] position){
        ArrayList<iAgent> cells = null;
        ArrayList<AbstractDiffusionNode> diffusion_nodes = DiffusionNodeManager.getInstance().getAllDiffusionLeaves();

        for(AbstractDiffusionNode diffusion_node : diffusion_nodes)
            if(diffusion_node.contains(position))
                cells = diffusion_node.getCells();

        double total = 0;
        int n = 0;
        if(cells == null)
            return 0.0;

        for(iAgent cell : cells){
            total += cell.getGeometry().getPressure();
            n++;
        }

        return total;
    }

    public String getName(){
        return "total_pressure";
    }
}
