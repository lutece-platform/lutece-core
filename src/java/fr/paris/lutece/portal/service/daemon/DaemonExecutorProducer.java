package fr.paris.lutece.portal.service.daemon;

import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import fr.paris.lutece.portal.service.util.ConfigValueUtil;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;

@ApplicationScoped
public class DaemonExecutorProducer {
    private static final String PROPERTY_CORE_POOL_SIZE = "daemon.ScheduledThreadCorePoolSize";
    private static final String PROPERTY_MAXIMUM_POOL_SIZE = "daemon.maximumPoolSize";
    private static final String PROPERTY_KEEP_ALIVE_TIME = "daemon.keepAliveTime";
    private static final int DEFAULT_CORE_POOL_SIZE = 1;
    private static final int DEFAULT_MAXIMUM_POOL_SIZE = 30;
    private static final long DEFAULT_KEEP_ALIVE_TIME = 60;
    private static final String DEFAULT_TIME_UNIT = "SECONDS";

	@Inject 
	DaemonThreadFactory _daemonThreadFactory;
	
    // Optional: an empty value given by the operator is missing for MicroProfile Config, and a String or number injection point would make
    // the deployment fail (LUT-36274, LUT-36318); an empty or blank value is the default value
	@Inject
    @ConfigProperty(name = PROPERTY_CORE_POOL_SIZE)
    private Optional<String> corePoolSizeValue = Optional.empty( );
    @Inject
    @ConfigProperty(name = PROPERTY_MAXIMUM_POOL_SIZE)
    private Optional<String> maximumPoolSizeValue = Optional.empty( );
    @Inject
    @ConfigProperty(name = PROPERTY_KEEP_ALIVE_TIME)
    private Optional<String> keepAliveTimeValue = Optional.empty( );
    @Inject
    @ConfigProperty(name = "daemon.timeUnit")
    private Optional<String> timeUnitString = Optional.empty( );

    private int corePoolSize;
    private int maximumPoolSize;
    private long keepAliveTime;
    private TimeUnit timeUnit;
	
    @PostConstruct
    private void init() {
        // Convert the injected string to TimeUnit enum
        corePoolSize = ConfigValueUtil.getInt( corePoolSizeValue, PROPERTY_CORE_POOL_SIZE, DEFAULT_CORE_POOL_SIZE );
        maximumPoolSize = ConfigValueUtil.getInt( maximumPoolSizeValue, PROPERTY_MAXIMUM_POOL_SIZE, DEFAULT_MAXIMUM_POOL_SIZE );
        keepAliveTime = ConfigValueUtil.getLong( keepAliveTimeValue, PROPERTY_KEEP_ALIVE_TIME, DEFAULT_KEEP_ALIVE_TIME );
        timeUnit = TimeUnit.valueOf( ConfigValueUtil.getValue( timeUnitString, DEFAULT_TIME_UNIT ) );
    }
	
	@Produces
	@ApplicationScoped
	@DaemonExecutor
	public ExecutorService executorServiceProduces() {		
		return new ThreadPoolExecutor (
				corePoolSize,
				maximumPoolSize,
				keepAliveTime,
				timeUnit,
				new SynchronousQueue<>(),
				_daemonThreadFactory			    
		);
	} 
}
