
import request from '@/utils/request'

export function getHealth() {
  return request.get('/health')
}

export function getDatabaseHealth() {
  return request.get('/health/database')
}
