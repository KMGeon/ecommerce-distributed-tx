#!/bin/bash

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Function to print colored messages
print_message() {
    echo -e "${GREEN}[INFO]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[WARN]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

print_header() {
    echo -e "${BLUE}================================${NC}"
    echo -e "${BLUE}$1${NC}"
    echo -e "${BLUE}================================${NC}"
}

# Check service status
check_service_status() {
    local service_name=$1
    local port=$2
    
    # Check PID file
    if [ -f "logs/${service_name}.pid" ]; then
        local pid=$(cat "logs/${service_name}.pid")
        if kill -0 $pid 2>/dev/null; then
            local status="${GREEN}RUNNING${NC}"
            local pid_info="(PID: $pid)"
        else
            local status="${RED}STOPPED${NC}"
            local pid_info="(PID file exists but process not running)"
        fi
    else
        local status="${RED}STOPPED${NC}"
        local pid_info="(No PID file)"
    fi
    
    # Check port
    local port_status=""
    if lsof -ti:$port >/dev/null 2>&1; then
        port_status="${GREEN}Port $port: LISTENING${NC}"
    else
        port_status="${RED}Port $port: NOT LISTENING${NC}"
    fi
    
    # Check HTTP endpoint
    local http_status=""
    if curl -s -f "http://localhost:$port/actuator/health" >/dev/null 2>&1; then
        http_status="${GREEN}Health Check: PASS${NC}"
    elif curl -s -f "http://localhost:$port/" >/dev/null 2>&1; then
        http_status="${YELLOW}Health Check: NO ACTUATOR${NC}"
    else
        http_status="${RED}Health Check: FAIL${NC}"
    fi
    
    echo -e "  ${BLUE}$service_name:${NC}"
    echo -e "    Status: $status $pid_info"
    echo -e "    $port_status"
    echo -e "    $http_status"
    echo
}

# Check infrastructure status
check_infrastructure() {
    print_header "Infrastructure Status"
    
    # Check Docker containers
    if docker-compose ps | grep -q "mysql"; then
        local mysql_status=$(docker-compose ps mysql | tail -n +3 | awk '{print $4}')
        if [ "$mysql_status" = "Up" ]; then
            echo -e "  ${BLUE}MySQL:${NC} ${GREEN}RUNNING${NC} (Port 3306)"
        else
            echo -e "  ${BLUE}MySQL:${NC} ${RED}$mysql_status${NC}"
        fi
    else
        echo -e "  ${BLUE}MySQL:${NC} ${RED}NOT RUNNING${NC}"
    fi
    
    if docker-compose ps | grep -q "redis"; then
        local redis_status=$(docker-compose ps redis | tail -n +3 | awk '{print $4}')
        if [ "$redis_status" = "Up" ]; then
            echo -e "  ${BLUE}Redis:${NC} ${GREEN}RUNNING${NC} (Port 6379)"
        else
            echo -e "  ${BLUE}Redis:${NC} ${RED}$redis_status${NC}"
        fi
    else
        echo -e "  ${BLUE}Redis:${NC} ${RED}NOT RUNNING${NC}"
    fi
    
    echo
}

# Show log tail
show_logs() {
    if [ "$1" = "--logs" ]; then
        print_header "Recent Logs (last 10 lines each)"
        
        for service in order point product; do
            if [ -f "logs/${service}.log" ]; then
                echo -e "${BLUE}=== $service ====${NC}"
                tail -n 10 "logs/${service}.log"
                echo
            fi
        done
    fi
}

# Main execution
main() {
    print_header "E-Commerce Microservices Status"
    
    # Check infrastructure
    check_infrastructure
    
    # Check microservices
    print_header "Microservices Status"
    check_service_status "order" "8083"
    check_service_status "point" "8081"
    check_service_status "product" "8082"
    
    # Show URLs if services are running
    print_header "Service URLs"
    echo -e "  ${BLUE}Order Service:${NC}   http://localhost:8083"
    echo -e "  ${BLUE}Point Service:${NC}   http://localhost:8081"
    echo -e "  ${BLUE}Product Service:${NC} http://localhost:8082"
    echo
    
    # Show logs if requested
    show_logs "$1"
    
    print_message "Use './status-microservices.sh --logs' to see recent logs"
}

# Run main function
main "$@"