package simbiotics.library.world;

import simbiotics.plugs.interfaces.iWorldTemplate;
import simbiotics.utils.json.BindingField;

/**
 * Created by jonny on 09/11/17.
 */
public class World3D implements iWorldTemplate {

    @BindingField
    public double world_x = 100;
    public double world_y = 20;
    public double world_z = 100;

    public World3D(){}
    public World3D(double world_x, double world_y, double world_z){
        this.world_x = world_x;
        this.world_y = world_y;
        this.world_z = world_z;
    }

}
