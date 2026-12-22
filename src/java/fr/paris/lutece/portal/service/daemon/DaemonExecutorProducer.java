package fr.paris.lutece.portal.service.daemon;

import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;

@ApplicationScoped
public class DaemonExecutorProducer {
    private static final String DEFAULT_TIME_UNIT = "SECONDS";

	@Inject 
	DaemonThreadFactory _daemonThreadFactory;
	
	@Inject
    @ConfigProperty(name = "daemon.ScheduledThreadCorePoolSize", defaultValue = "1")
    private int corePoolSize;
    @Inject
    @ConfigProperty(name = "daemon.maximumPoolSize", defaultValue = "30")
    private int maximumPoolSize;
    @Inject
    @ConfigProperty(name = "daemon.keepAliveTime", defaultValue = "60")
    private long keepAliveTime;
    // Optional: an empty value given by the operator is missing for MicroProfile Config, and a String injection point would make the
    // deployment fail (LUT-36274)
    @Inject
    @ConfigProperty(name = "daemon.timeUnit")
    private Optional<String> timeUnitString = Optional.empty( );

    private TimeUnit timeUnit;
	
    @PostConstruct
    private void init() {
        // Convert the injected string to TimeUnit enum
        timeUnit = TimeUnit.valueOf( timeUnitString.map( String::trim ).filter( strValue -> !strValue.isEmpty( ) ).orElse( DEFAULT_TIME_UNIT ) );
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
