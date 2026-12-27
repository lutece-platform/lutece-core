package fr.paris.lutece.util;
import java.util.Set;

import org.eclipse.microprofile.config.spi.ConfigSource;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * MicroProfile {@code ConfigSource} exposing the base Lutece configuration, that is every
 * {@code .properties} file except those located under the {@code override/} and {@code override/plugins}
 * directories. The override files are exposed by {@link LuteceOverrideConfigSource} with a higher ordinal.
 */
public class LuteceConfigSource implements ConfigSource{
    private static final Logger LOGGER = LogManager.getLogger( );

    private static final String PATH_CONF = "WEB-INF/conf/";

	public LuteceConfigSource ( ){
    	AppInitPropertiesService.init(PATH_CONF);
	}
	@Override
    public int getOrdinal() {
        return 150;
    }

	@Override
	public String getName() {

		return LuteceConfigSource.class.getSimpleName( );
	}

	@Override
    public Set<String> getPropertyNames( )
    {
      return AppInitPropertiesService.getBasePropertiesName( );
    }

	@Override
    public String getValue( String strProperty )
    {
        String strValue = null;
        try
        {
            strValue = AppInitPropertiesService.getBaseProperty( strProperty );
        }
        catch( Exception e )
        {
            // This shouldn't happen. It happens only if Config API impl is calling getPropertyNames before CDI AppInitExtension (WildFly)
            LOGGER.error(
                    "LuteceConfigSource initialization error, due to Config API calling getPropertyNames and so getValue before CDI AppInitExtension", e );
        }
        return strValue;
    }
}
